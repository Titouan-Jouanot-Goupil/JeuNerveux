package com.example.app.tools;

import com.example.app.core.Text;
import com.example.app.creature.Moment;
import com.example.app.creature.Moves;
import com.example.app.game.AnimalType;
import com.example.app.game.CreatureArt;
import com.example.app.game.HeroRoster;
import com.example.app.game.Points;
import com.example.app.game.Stats;
import com.example.app.game.Unit;
import com.example.app.game.World;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The creatures as the sprite makers draw them, for the creature designer: {@code CreatureLooks <folder> [ids]} writes, for each
 * species of {@code -Djn.creatures} (all of them without ids), a sheet like a painted creature's, {@value #SQUARES} squares a
 * tile as the designer paints. The text beside the picture also gives the landmarks on its feet, the size of each use on screen and
 * the creature's strength.
 */
public final class CreatureLooks {

    private static final int TS = 48, SQUARES = 32;

    private CreatureLooks() {
    }

    public static void main(String[] args) throws IOException {
        System.setProperty("java.awt.headless", "true");
        AnimalType[] all;
        try {
            all = AnimalType.values();
        } catch (ExceptionInInitializerError e) {
            Throwable why = e;
            while (why.getCause() != null) {
                why = why.getCause();
            }
            System.out.println("the game cannot read the table: " + why.getMessage());
            System.exit(1);
            return;
        }
        List<String> only = List.of(args).subList(1, args.length);
        Path out = Path.of(args[0]);
        Files.createDirectories(out);
        Arrays.stream(all).parallel().filter(t -> only.isEmpty() || only.contains(t.id)).forEach(t -> {
            try {
                write(out, t, Math.max(8, 2 * (int) Math.round(t.size * SQUARES / 2)));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    /** The size on screen of a creature of some tiles. */
    private static int size(AnimalType t, double tiles) {
        Unit u = new Unit(t, Unit.TEAM_WILD, TS);
        u.setSize(tiles, TS);
        u.drawScale = World.drawScale(u);
        return 3 * AtlasBake.canvas(u.drawPx());
    }

    private static void write(Path folder, AnimalType t, int squares) throws IOException {
        Moves moves = CreatureArt.moves(t);
        List<Moment> pictures = moves.pictures();
        BufferedImage sheet = new BufferedImage(pictures.size() * squares, squares, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = sheet.createGraphics();
        for (int i = 0; i < pictures.size(); i++) {
            g.drawImage(CreatureArt.draw(t, squares, pictures.get(i)), i * squares, 0, null);
        }
        g.dispose();
        ImageIO.write(sheet, "png", folder.resolve(t.id + ".png").toFile());
        double hero = t.tamedSize() * HeroRoster.SIZE_MUL;
        StringBuilder motion = new StringBuilder();
        moves.text().forEach((k, v) -> motion.append(k).append(" = ").append(v).append("\n"));
        moves.landmarks().forEach((k, v) -> motion.append(k).append(" = ").append(v).append("\n"));
        Stats wild = t.wildStats(), tamed = t.tamedStats();
        String text = motion + "view.Wild = " + size(t, t.size) + "\nview.Army = " + size(t, t.tamedSize()) + "\nview.Hero = " + size(t, hero)
                + "\nview.Panel = " + 3 * AtlasBake.canvas(44) + "\nview.Icon = " + 3 * AtlasBake.canvas(18)
                + "\ninfo = " + String.format(Locale.ROOT, "%s, level %d. Defense %s, penetration %s. Wild: %s health, %s strength. In the army: %s health, %s strength.",
                t.kind.name().toLowerCase(Locale.ROOT), t.level(), Points.told(wild.defense()), Points.told(wild.penetration()), Text.num(wild.health()),
                Text.num(wild.strength()), Text.num(tamed.health()), Text.num(tamed.strength()))
                + "\n";
        Files.writeString(folder.resolve(t.id + ".properties"), text, StandardCharsets.UTF_8);
    }
}
