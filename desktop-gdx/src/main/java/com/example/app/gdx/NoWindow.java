package com.example.app.gdx;

import com.example.app.utils.GameVersion;

import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.Platform;
import org.lwjgl.system.windows.User32;

import java.nio.file.Path;

/** Tells the player why the game did not start: opened by a double-click it has no console, and without OpenGL no window either. */
final class NoWindow {
    private static final int ERROR_ICON = 0x10;

    private NoWindow() {
    }

    /** `details`: the crash file, or null. */
    static void tell(Path details) {
        String text = "The game could not start.\n\nIt needs a graphics card with OpenGL 2.0 or later. Most often the card's driver is missing or "
                + "too old: install the one of its maker, or run Windows Update, then start the game again."
                + (details == null ? "" : "\n\nDetails for the developer:\n" + details);
        System.err.println(text);
        if (Platform.get() == Platform.WINDOWS) {
            show(0, text);
        }
    }

    /** Windows' own message box, until it is closed; 0 when it could not be shown. owner: the window it belongs to, 0 for none. */
    static int show(long owner, String text) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            long messageBox = User32.getLibrary().getFunctionAddress("MessageBoxW");
            return messageBox == 0 ? 0
                    : JNI.callPPPI(owner, MemoryUtil.memAddress(stack.UTF16(text)), MemoryUtil.memAddress(stack.UTF16(GameVersion.NAME)), ERROR_ICON, messageBox);
        }
    }
}
