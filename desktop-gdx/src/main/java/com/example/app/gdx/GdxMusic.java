package com.example.app.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.AudioDevice;
import com.example.app.music.Player;
import com.example.app.music.Tune;

/** The music's loudspeaker on libGDX. */
final class GdxMusic implements Player.Loudspeaker {

    private final AudioDevice device = Gdx.audio.newAudioDevice(Tune.RATE, true);

    @Override
    public void play(short[] samples) {
        device.writeSamples(samples, 0, samples.length);
    }

    @Override
    public void dispose() {
        device.dispose();
    }
}
