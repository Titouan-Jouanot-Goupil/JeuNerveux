package com.example.app;

import java.io.DataOutputStream;
import java.io.FileOutputStream;
import java.util.Random;

/**
 * The game's theme, a small chiptune made in code (4.20.17, the user, GitHub #26 "make new music", answer "start with
 * small chiptune"): 16 bars in A minor at 132 beats a minute (about 29 s, looped), four channels like an old console:
 * a pulse-wave lead, a thin pulse arpeggio of the chords, a triangle bass and noise drums. Rendered once to 16-bit PCM.
 * Dev: {@code java -cp core/build/classes/java/main com.example.app.Chiptune out.wav} writes it to a file. Since 5.2.5 a rule of
 * the core (no Java sound): Swing plays it with a Clip (Sound), libGDX with an AudioDevice (GdxMusic).
 */
public final class Chiptune {

    /** Samples a second; 16-bit signed little-endian mono. */
    public static final float RATE = 22050;
    private static final double BPM = 132, STEP = 60 / BPM / 4;     // a sixteenth, in seconds
    private static final int STEPS_PER_BAR = 16;

    // Chords, one a bar (MIDI notes of the triad, the bass root)
    private static final int[][] CHORDS = {
            {57, 60, 64, 45}, {53, 57, 60, 41}, {60, 64, 67, 48}, {55, 59, 62, 43},    // Am F C G
            {57, 60, 64, 45}, {53, 57, 60, 41}, {55, 59, 62, 43}, {52, 56, 59, 40},    // Am F G E
            {50, 53, 57, 38}, {57, 60, 64, 45}, {53, 57, 60, 41}, {52, 56, 59, 40},    // Dm Am F E
            {50, 53, 57, 38}, {57, 60, 64, 45}, {52, 56, 59, 40}, {57, 60, 64, 45}};   // Dm Am E Am
    private static final int A = 81, B = 83, C = 84, D = 86, E = 88, F = 89, G = 79, GS = 80, R = -1;
    // The lead, bar by bar: note, length in sixteenths (R = rest); played an octave lower (A = A4, C = C5...)
    private static final int[][] LEAD = {
            {E - 12, 4, A, 4, C, 2, B, 2, A, 4},
            {C, 6, A, 2, F - 12, 4, A, 4},
            {G, 4, E - 12, 4, G, 2, A, 2, G, 4},
            {D - 12, 6, E - 12, 2, G, 4, B, 4},
            {A, 4, C, 4, E, 4, D, 2, C, 2},
            {C, 4, A, 4, F - 12, 4, A, 4},
            {B, 4, G, 4, D - 12, 4, G, 2, B, 2},
            {GS, 6, B, 2, E, 8},
            {F - 12, 4, A, 4, D, 6, C, 2},
            {C, 4, B, 2, A, 2, E - 12, 8},
            {F - 12, 4, G, 4, A, 4, C, 4},
            {B, 8, GS, 4, E - 12, 4},
            {D, 4, F, 4, E, 4, D, 4},
            {C, 4, E, 4, A, 8},
            {B, 4, D, 4, GS, 4, B, 4},
            {A, 12, R, 4}};

    private static byte[] pcm;

    private Chiptune() {
    }

    /** The theme as 16-bit little-endian mono PCM at {@link #RATE} (rendered on the first call). */
    public static synchronized byte[] pcm() {
        if (pcm == null) {
            pcm = render();
        }
        return pcm;
    }

    private static double freq(int midi) {
        return 440 * Math.pow(2, (midi - 69) / 12.0);
    }

    private static byte[] render() {
        int bars = CHORDS.length;
        int total = (int) Math.round(bars * STEPS_PER_BAR * STEP * RATE);
        double[] mix = new double[total];
        for (int bar = 0; bar < bars; bar++) {
            double barStart = bar * STEPS_PER_BAR * STEP;
            int[] chord = CHORDS[bar];
            // Lead: pulse 25 %
            int step = 0;
            for (int k = 0; k < LEAD[bar].length; k += 2) {
                int note = LEAD[bar][k], len = LEAD[bar][k + 1];
                if (note != R) {
                    tone(mix, barStart + step * STEP, len * STEP, freq(note - 12), 0.25, 0.20, len >= 6);
                }
                step += len;
            }
            // Arpeggio: the chord a sixteenth at a time, under the lead, pulse 12.5 %
            for (int s = 0; s < STEPS_PER_BAR; s++) {
                int note = chord[s % 3];
                tone(mix, barStart + s * STEP, STEP, freq(note), 0.125, 0.07, false);
            }
            // Bass: triangle, root and octave in eighths
            for (int s = 0; s < STEPS_PER_BAR; s += 2) {
                int note = chord[3] + (s % 4 == 2 ? 12 : 0);
                triangle(mix, barStart + s * STEP, 2 * STEP * 0.9, freq(note), 0.26);
            }
            // Drums: kick on beats 1 and 3, snare on 2 and 4, a hat every eighth
            Random rnd = new Random(1000 + bar);
            for (int s = 0; s < STEPS_PER_BAR; s += 2) {
                double t = barStart + s * STEP;
                if (s % 8 == 0) {
                    kick(mix, t, 0.30);
                } else if (s % 8 == 4) {
                    noise(mix, t, 0.14, 0.11, false, rnd);
                }
                noise(mix, t, 0.035, 0.05, true, rnd);
            }
        }
        byte[] out = new byte[total * 2];
        for (int i = 0; i < total; i++) {
            int v = (int) Math.round(Math.max(-1, Math.min(1, mix[i])) * 32000);
            out[2 * i] = (byte) v;
            out[2 * i + 1] = (byte) (v >> 8);
        }
        return out;
    }

    /** A pulse-wave note with a short attack, a decay to 70 % and a release (no clicks); vibrato on long notes. */
    private static void tone(double[] mix, double start, double len, double f, double duty, double vol, boolean vibrato) {
        int i0 = (int) Math.round(start * RATE), n = (int) Math.round(len * RATE);
        double phase = 0;
        for (int i = 0; i < n && i0 + i < mix.length; i++) {
            double t = i / RATE;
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
            double t = i / RATE;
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
            mix[i0 + i] += out * vol * Math.exp(-i / RATE / (len / 3));
        }
    }

    /** Dev: writes the theme to a WAV file, and its loudest sample. */
    public static void main(String[] args) throws Exception {
        byte[] data = pcm();
        int peak = 0;
        for (int i = 0; i < data.length; i += 2) {
            peak = Math.max(peak, Math.abs((short) ((data[i] & 255) | data[i + 1] << 8)));
        }
        String f = args.length > 0 ? args[0] : "chiptune.wav";
        // A WAVE file: its 44-byte header (PCM, mono, 16 bits), then the samples
        int rate = (int) RATE;
        try (DataOutputStream out = new DataOutputStream(new FileOutputStream(f))) {
            out.writeBytes("RIFF");
            out.writeInt(Integer.reverseBytes(36 + data.length));
            out.writeBytes("WAVEfmt ");
            out.writeInt(Integer.reverseBytes(16));
            out.writeShort(Short.reverseBytes((short) 1));
            out.writeShort(Short.reverseBytes((short) 1));
            out.writeInt(Integer.reverseBytes(rate));
            out.writeInt(Integer.reverseBytes(rate * 2));
            out.writeShort(Short.reverseBytes((short) 2));
            out.writeShort(Short.reverseBytes((short) 16));
            out.writeBytes("data");
            out.writeInt(Integer.reverseBytes(data.length));
            out.write(data);
        }
        System.out.printf("%s: %.1f s, peak %d of 32767%n", f, data.length / 2 / RATE, peak);
    }
}
