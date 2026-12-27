package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Keys;
import com.example.app.game.AdventureMode;
import com.example.app.game.EndlessMode;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.music.Jukebox;
import com.example.app.music.Player;
import com.example.app.music.Score;
import com.example.app.music.Track;
import com.example.app.music.Tune;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** The soundtrack: every piece can be played, and the right one is heard. */
final class MusicTest {

    /** The whole piece once, in one run of samples. */
    private static short[] whole(Track track) throws IOException {
        Tune tune = new Tune(Score.load(track));
        short[] all = {};
        for (int b = 0; b < tune.bars(); b++) {
            short[] bar = tune.next();
            int at = all.length;
            all = Arrays.copyOf(all, at + bar.length);
            System.arraycopy(bar, 0, all, at, bar.length);
        }
        return all;
    }

    private static double loudness(short[] samples) {
        double sum = 0;
        for (short s : samples) {
            sum += (double) s * s;
        }
        return Math.sqrt(sum / samples.length);
    }

    @Check("each zone, each zone's boss, the menu, Endless and the phoenix have a music of their own, none cut, none far louder")
    void everyPiece() throws IOException {
        same("pieces", 23, Track.all().size());
        Set<Integer> heard = new HashSet<>();
        double quietest = Double.MAX_VALUE, loudest = 0;
        for (Track t : Track.all()) {
            short[] samples = whole(t);
            int peak = 0;
            for (short s : samples) {
                peak = Math.max(peak, Math.abs(s));
            }
            isTrue(t.name() + " is not cut at the top: " + peak, peak < 31900);
            isTrue(t.name() + " lasts more than 25 s before it starts again", samples.length > 25 * Tune.RATE);
            isTrue(t.name() + " is not another one's", heard.add(Arrays.hashCode(samples)));
            quietest = Math.min(quietest, loudness(samples));
            loudest = Math.max(loudest, loudness(samples));
        }
        isTrue("the loudest is less than twice the quietest: " + quietest + " to " + loudest, loudest < 2 * quietest);
    }

    @Check("a score with a mistake is refused with its line, never played wrong")
    void mistakes() {
        for (String wrong : new String[]{"C | C4:4 E4:4", "C | H4:16", "Xm | C4:16", "tempo fast", "arp triangle 0.1 012", "drum 1"}) {
            try {
                Score.parse("lead triangle 0.2\nsection A\n" + wrong + "\nplay A");
                isTrue("refused: " + wrong, false);
            } catch (IOException e) {
                isTrue("names line 3: " + e.getMessage(), e.getMessage().startsWith("line 3"));
            }
        }
    }

    @Check("one music at a time: the first fades out before the next begins from its start")
    void oneAtATime() throws IOException {
        Jukebox box = new Jukebox();
        short[] menu = whole(Track.MENU), zone = whole(Track.zone(6)), out = new short[Tune.RATE];
        isTrue("nothing asked for: nothing to hear", !box.fill(out));
        box.play(Track.MENU);
        isTrue("plays", box.fill(out));
        same("the menu's first second", Arrays.hashCode(Arrays.copyOf(menu, out.length)), Arrays.hashCode(out));
        box.play(Track.zone(6));
        box.fill(out);
        int fade = (int) (0.6 * Tune.RATE), left = out.length - fade;
        for (int i = 0; i < fade; i++) {
            isTrue("only the menu, softer and softer", Math.abs(out[i]) <= Math.abs(menu[out.length + i]) * (fade - i) / (double) fade + 1);
        }
        same("then only the zone's, from its start", Arrays.hashCode(Arrays.copyOf(zone, left)),
                Arrays.hashCode(Arrays.copyOfRange(out, fade, out.length)));
        box.play(null);
        isTrue("silence asked for: it fades first", box.fill(new short[100]));
        box.fill(out);
        isTrue("then nothing is left", !box.fill(out));
        same("silence", 0.0, loudness(out));
    }

    private static HeadlessApp adventure() {
        SaveData save = SaveData.create(1);
        save.bots.setProperty("bots.count", "0");
        HeadlessApp app = HeadlessApp.adventure(save);
        Unit p = app.world().player;
        p.baseMaxHp = p.maxHp = p.hp = 1e12;
        return app;
    }

    private static Track last(HeadlessApp app) {
        return app.played.get(app.played.size() - 1);
    }

    /** A loudspeaker that stops working at its first samples, or only counts them. */
    private record Speaker(boolean broken, CountDownLatch heard, CountDownLatch gone) implements Player.Loudspeaker {
        @Override
        public void play(short[] samples) {
            heard.countDown();
            if (broken) {
                throw new IllegalStateException("unplugged");
            }
        }

        @Override
        public void dispose() {
            gone.countDown();
            if (broken) {
                throw new IllegalStateException("still unplugged");
            }
        }
    }

    @Check("a loudspeaker that stops working is let go, even if that fails too, and the next music gets another: no error is left to end the game")
    void loudspeakerFails() throws InterruptedException {
        List<Throwable> left = Collections.synchronizedList(new ArrayList<>());
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> left.add(error));
        List<Speaker> made = new ArrayList<>();
        Player player = new Player(() -> {
            made.add(new Speaker(made.isEmpty(), new CountDownLatch(1), new CountDownLatch(1)));
            return made.getLast();
        });
        player.play(Track.all().get(0));
        isTrue("let go", made.getFirst().gone.await(10, TimeUnit.SECONDS));
        player.play(Track.all().get(1));
        same("loudspeakers", 2, made.size());
        isTrue("heard again", made.getLast().heard.await(10, TimeUnit.SECONDS));
        player.close();
        isTrue("let go at the end", made.getLast().gone.await(10, TimeUnit.SECONDS));
        Thread.setDefaultUncaughtExceptionHandler(null);
        same("errors left", List.of(), left);
    }

    @Check("the menu has its music")
    void menu() {
        HeadlessApp app = new HeadlessApp();
        app.start();
        app.steps(60);
        same("played", List.of(Track.MENU), app.played);
    }

    @Check("the zone the player walks in, then the boss they come near, and the zone again once it fell")
    void zonesAndBosses() {
        HeadlessApp app = adventure();
        World w = app.world();
        AdventureMode mode = (AdventureMode) w.mode;
        app.steps(5);
        same("the first zone", Track.zone(0), last(app));
        int[] place = mode.info().boss[2];
        w.player.setPosition((place[0] + 4) * w.ts, place[1] * w.ts);
        app.steps(60);
        same("not at once", Track.zone(0), last(app));
        app.steps(120);
        same("the boss of the third zone", Track.boss(2), last(app));
        Unit boss = w.units.stream().filter(u -> !u.dead && u.type != null && u.type.isZoneBoss()).findFirst().orElseThrow();
        w.damage(boss, 2 * boss.maxToughness(), w.player);
        app.steps(240);
        same("a moment after its fall", Track.boss(2), last(app));
        app.steps(180);
        same("its zone", Track.zone(2), last(app));
    }

    @Check("near the phoenix its own music, in Endless the one of Endless")
    void phoenixAndEndless() {
        HeadlessApp app = adventure();
        World w = app.world();
        var phoenix = ((AdventureMode) w.mode).phoenix();
        isTrue("the phoenix is there", phoenix.exists());
        app.steps(5);
        for (int i = 0; i < 180; i++) {
            w.player.setPosition(phoenix.x() + 5 * w.ts, phoenix.y());
            app.steps(1);
        }
        same("phoenix", Track.PHOENIX, last(app));
        app.startRun(new EndlessMode());
        app.steps(1);
        app.steps(400);
        same("Endless", Track.ENDLESS, last(app));
    }

    @Check("the music key stops the music and starts the one of the moment again")
    void musicKey() {
        HeadlessApp app = adventure();
        app.steps(5);
        app.press(Keys.VK_N);
        isTrue("off", last(app) == null);
        int told = app.played.size();
        app.steps(60);
        same("stays off", told, app.played.size());
        app.press(Keys.VK_N);
        same("on again", Track.zone(0), last(app));
    }
}
