package com.example.app.debug;

import com.example.app.music.Score;
import com.example.app.music.Track;
import com.example.app.music.Tune;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;

/** Dev: a music of the game written to a WAV file, played once through, to hear it without playing. */
final class MusicFile {

    private MusicFile() {
    }

    /** {@code zone-1 out.wav}; without a name, the musics there are. */
    public static void main(String[] args) throws IOException {
        if (args.length < 2) {
            System.out.println("MusicFile <music> <file.wav>, where <music> is one of:");
            Track.all().forEach(t -> System.out.println("  " + t.name()));
            return;
        }
        Tune tune = new Tune(Score.load(new Track(args[0])));
        short[][] bars = new short[tune.bars()][];
        int length = 0, peak = 0;
        for (int b = 0; b < bars.length; b++) {
            bars[b] = tune.next();
            length += bars[b].length;
            for (short s : bars[b]) {
                peak = Math.max(peak, Math.abs(s));
            }
        }
        write(args[1], bars, length);
        System.out.printf("%s: %.1f s, peak %d of 32767%n", args[1], length / (double) Tune.RATE, peak);
    }

    /** A WAVE file: its 44-byte header (PCM, mono, 16 bits), then the samples. */
    private static void write(String file, short[][] bars, int length) throws IOException {
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(file)))) {
            out.writeBytes("RIFF");
            out.writeInt(Integer.reverseBytes(36 + 2 * length));
            out.writeBytes("WAVEfmt ");
            out.writeInt(Integer.reverseBytes(16));
            out.writeShort(Short.reverseBytes((short) 1));
            out.writeShort(Short.reverseBytes((short) 1));
            out.writeInt(Integer.reverseBytes(Tune.RATE));
            out.writeInt(Integer.reverseBytes(Tune.RATE * 2));
            out.writeShort(Short.reverseBytes((short) 2));
            out.writeShort(Short.reverseBytes((short) 16));
            out.writeBytes("data");
            out.writeInt(Integer.reverseBytes(2 * length));
            for (short[] bar : bars) {
                for (short s : bar) {
                    out.writeShort(Short.reverseBytes(s));
                }
            }
        }
    }
}
