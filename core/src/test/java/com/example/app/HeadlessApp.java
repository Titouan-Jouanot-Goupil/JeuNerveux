package com.example.app;

import com.example.app.handler.Keyboard;
import com.example.app.handler.Mouse;
import com.example.app.screen.App;

import java.io.File;

/** The game without a window, a picture or a sound: its rules, screens and autopilot, one step at a time. */
final class HeadlessApp extends App {

    private boolean over;

    HeadlessApp() {
        super(new Keyboard(), new Mouse());
    }

    void start() {
        begin();
    }

    boolean over() {
        return over;
    }

    @Override
    public int getFps() {
        return 60;
    }

    @Override
    public double getWorstFrameMs() {
        return 0;
    }

    @Override
    protected void music(boolean on) {
    }

    @Override
    protected void toggleFullscreen() {
    }

    @Override
    public void quit() {
        over = true;
    }

    @Override
    public void closeWindow() {
        over = true;
    }

    @Override
    public void savePicture(File file) {
    }
}
