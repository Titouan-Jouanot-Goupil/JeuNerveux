package com.example.app.music;

import java.util.Random;

/**
 * A score being played, on the voices of an old console: pulse and triangle waves and noise. It is made one bar at a time, as it is
 * heard: nothing to wait for, nothing to keep. At its end it starts again, the last notes ringing over the first.
 */
public final class Tune {

    /** Samples a second (16 bits, one channel). */
    public static final int RATE = 22050;
    /** The most that rings past the end of its bar: two echoes of the lead's last note. */
    private static final double TAIL_S = 4;
    private static final double LOUDEST = 32000;

    private final Score score;
    private final double step;
    /** The bars made so far, and what still rings after the last one. */
    private int made;
    private double[] ringing = new double[(int) (TAIL_S * RATE)];

    public Tune(Score score) {
        this.score = score;
        step = 60.0 / score.tempo / 4;
    }

    /** Bars until it starts again. */
    public int bars() {
        return score.bars.size();
    }

    /** The samples of its next bar. */
    public short[] next() {
        long from = Math.round(made * score.steps * step * RATE), to = Math.round((made + 1) * score.steps * step * RATE);
        int length = (int) (to - from);
        double[] mix = new double[length + ringing.length];
        System.arraycopy(ringing, 0, mix, 0, ringing.length);
        int at = made % bars();
        made++;
        Score.Bar bar = score.bars.get(at);
        lead(mix, bar);
        chord(mix, bar.chord());
        bass(mix, bar.chord());
        drums(mix, new Random(1000 + at));
        System.arraycopy(mix, length, ringing, 0, ringing.length);
        short[] out = new short[length];
        for (int i = 0; i < length; i++) {
            out[i] = (short) Math.round(Math.max(-1, Math.min(1, mix[i])) * LOUDEST);
        }
        return out;
    }

    // ------------------------------------------------------------------ the parts of a bar

    private void lead(double[] mix, Score.Bar bar) {
        Score.Part p = score.parts.get("lead");
        int at = 0;
        for (Score.Note n : bar.lead()) {
            if (n.midi() != Score.REST) {
                boolean vibrato = n.steps() >= 6;
                note(mix, at * step, n.steps() * step, n.midi(), p.duty(), p.volume(), vibrato);
                if (score.echoSteps > 0) {
                    note(mix, (at + score.echoSteps) * step, n.steps() * step, n.midi(), p.duty(), p.volume() * score.echo, vibrato);
                    note(mix, (at + 2 * score.echoSteps) * step, n.steps() * step, n.midi(), p.duty(),
                            p.volume() * score.echo * score.echo, vibrato);
                }
            }
            at += n.steps();
        }
    }

    /** The chord, one note after the other (0: its root, 1, 2..., a dot: none), and held under them all. */
    private void chord(double[] mix, Score.Chord chord) {
        Score.Part arp = score.parts.get("arp"), pad = score.parts.get("pad");
        for (int s = 0; arp != null && s < score.steps; s++) {
            char c = arp.pattern().charAt(s);
            if (Character.isDigit(c)) {
                note(mix, s * step, held(arp.pattern(), s) * step, chord.tones()[c - '0'], arp.duty(), arp.volume(), false);
            }
        }
        for (int i = 0; pad != null && i < 3; i++) {
            note(mix, 0, score.steps * step, chord.tones()[i], pad.duty(), pad.volume(), false);
        }
    }

    /** r: the root, o: its octave, f: its fifth. */
    private void bass(double[] mix, Score.Chord chord) {
        Score.Part p = score.parts.get("bass");
        for (int s = 0; p != null && s < score.steps; s++) {
            int up = switch (p.pattern().charAt(s)) {
                case 'r' -> 0;
                case 'o' -> 12;
                case 'f' -> 7;
                default -> -1;
            };
            if (up >= 0) {
                note(mix, s * step, held(p.pattern(), s) * step * 0.9, chord.bass() + up, p.duty(), p.volume(), false);
            }
        }
    }

    /** Steps a note of a pattern lasts: itself and the dashes after it. */
    private static int held(String pattern, int at) {
        int n = 1;
        while (at + n < pattern.length() && pattern.charAt(at + n) == '-') {
            n++;
        }
        return n;
    }

    private void drums(double[] mix, Random rnd) {
        for (String drum : new String[]{"kick", "snare", "hat"}) {
            Score.Part p = score.parts.get(drum);
            for (int s = 0; p != null && s < score.steps; s++) {
                if (p.pattern().charAt(s) == 'x') {
                    switch (drum) {
                        case "kick" -> kick(mix, s * step, p.volume());
                        case "snare" -> noise(mix, s * step, 0.14, p.volume(), false, rnd);
                        default -> noise(mix, s * step, 0.035, p.volume(), true, rnd);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ the voices

    private static void note(double[] mix, double start, double len, int midi, double duty, double vol, boolean vibrato) {
        double f = 440 * Math.pow(2, (midi - 69) / 12.0);
        if (duty > 0) {
            pulse(mix, start, len, f, duty, vol, vibrato);
        } else {
            triangle(mix, start, len, f, vol);
        }
    }

    /** A pulse-wave note with a short attack, a decay to 70 % and a release (no clicks); vibrato on long notes. */
    private static void pulse(double[] mix, double start, double len, double f, double duty, double vol, boolean vibrato) {
        int i0 = (int) Math.round(start * RATE), n = (int) Math.round(len * RATE);
        double phase = 0;
        for (int i = 0; i < n && i0 + i < mix.length; i++) {
            double t = i / (double) RATE;
            double ff = vibrato && t > 0.15 ? f * (1 + 0.004 * Math.sin(2 * Math.PI * 5.5 * t)) : f;
            phase = (phase + ff / RATE) % 1;
            double env = Math.min(1, t / 0.005) * (0.7 + 0.3 * Math.exp(-t / 0.08)) * Math.min(1, (n - i) / (0.015 * RATE));
            mix[i0 + i] += (phase < duty ? 1 : -1) * vol * env;
        }
    }

    /** A triangle-wave note in 16 steps, like the old consoles' bass channel. */
    private static void triangle(double[] mix, double start, double len, double f, double vol) {
        int i0 = (int) Math.round(start * RATE), n = (int) Math.round(len * RATE);
        double phase = 0;
        for (int i = 0; i < n && i0 + i < mix.length; i++) {
            phase = (phase + f / RATE) % 1;
            double v = Math.round((4 * Math.abs(phase - 0.5) - 1) * 8) / 8.0;
            double env = Math.min(1, i / (0.004 * RATE)) * Math.min(1, (n - i) / (0.01 * RATE));
            mix[i0 + i] += v * vol * env;
        }
    }

    /** A kick: a sine falling from 150 to 50 Hz in 90 ms. */
    private static void kick(double[] mix, double start, double vol) {
        int i0 = (int) Math.round(start * RATE), n = (int) (0.09 * RATE);
        double phase = 0;
        for (int i = 0; i < n && i0 + i < mix.length; i++) {
            double t = i / (double) RATE;
            phase += (50 + 100 * Math.exp(-t / 0.03)) / RATE;
            mix[i0 + i] += Math.sin(2 * Math.PI * phase) * vol * Math.exp(-t / 0.04);
        }
    }

    /** A noise burst: a snare, or a hat (only the hiss, its low part taken out). */
    private static void noise(double[] mix, double start, double len, double vol, boolean hat, Random rnd) {
        int i0 = (int) Math.round(start * RATE), n = (int) (len * RATE);
        double last = 0;
        for (int i = 0; i < n && i0 + i < mix.length; i++) {
            double v = rnd.nextDouble() * 2 - 1, out = hat ? (v - last) * 0.5 : v;
            last = v;
            mix[i0 + i] += out * vol * Math.exp(-i / (double) RATE / (len / 3));
        }
    }
}
