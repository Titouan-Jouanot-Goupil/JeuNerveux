package com.example.app;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import java.net.URL;

/**
 * The music: one clip at a time (4.20.5, the user, #26 "multiple music are played at once"). Opening a track closes the
 * one before, stopping closes the clip, and a track already playing is not opened again. Until 4.20.4 every restart
 * opened a new clip and only stopped the old one, so clips piled up.
 */
public class Sound {

    // STATIC
    /** The first music (until 4.20.16), /sounds/introscene.wav: kept, no longer played. */
    public final static int INTRO_SCENE = 0;
    /** The chiptune made in code (4.20.17, the user, #26 "make new music", "start with small chiptune"). */
    public final static int CHIPTUNE = 1;
    /** The track played on the title and in the game. */
    public final static int THEME = CHIPTUNE;
    /** The chiptune's samples (core's Chiptune since 5.2.5): 16-bit signed little-endian mono. */
    static final AudioFormat FORMAT = new AudioFormat(Chiptune.RATE, 16, 1, true, false);
    /** Clips open in this game: 0 or 1 (log). */
    private static int openClips;

    // CLASS VARIABLES
    Clip clip;
    private int track = -1;
    URL[] soundURL = new URL[30];


    public Sound() {

        soundURL[INTRO_SCENE] = getClass().getResource("/sounds/introscene.wav");
    }

    /** Opens track i (closing the clip before) and loops it; nothing if it is already playing. */
    public void playLooped(int i) {
        if (clip != null && track == i && clip.isRunning()) {
            return;
        }
        close();
        try {
            clip = AudioSystem.getClip();
            if (i == CHIPTUNE) {
                byte[] pcm = Chiptune.pcm();
                clip.open(FORMAT, pcm, 0, pcm.length);
            } else {
                AudioInputStream ais = AudioSystem.getAudioInputStream(soundURL[i]);
                clip.open(ais);
            }
            track = i;
            openClips++;
            clip.loop(Clip.LOOP_CONTINUOUSLY);
            System.out.println("[MUSIC] track " + i + " playing (open clips: " + openClips + ")");
        } catch (Exception e) {
            clip = null;
            track = -1;
            System.out.println("[MUSIC] track " + i + " not played: " + e);
        }
    }

    /** Stops and closes the clip. */
    public void close() {
        if (clip != null) {
            clip.stop();
            clip.close();
            clip = null;
            track = -1;
            openClips--;
            System.out.println("[MUSIC] stopped (open clips: " + openClips + ")");
        }
    }
}
