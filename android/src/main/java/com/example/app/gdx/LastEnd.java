package com.example.app.gdx;

import android.app.ActivityManager;
import android.app.ActivityManager.RunningAppProcessInfo;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.os.Build;
import com.example.app.debug.CrashFile;

import java.util.List;

/** Why the game ended last time while it was played, when it had no time to say it itself: the title tells it. */
final class LastEnd {

    private LastEnd() {
    }

    /** One line, or null when it ended as it should. */
    static String told(Context app) {
        String error = CrashFile.takeUntold();
        String why = error != null ? "an error, " + error : Build.VERSION.SDK_INT >= 30 ? byAndroid(app) : null;
        return why == null ? null : "The game closed by itself last time: " + why;
    }

    /** What Android wrote down of it (since Android 11); a game out of sight may be ended at any time, that is no news. */
    private static String byAndroid(Context app) {
        List<ApplicationExitInfo> ends = app.getSystemService(ActivityManager.class).getHistoricalProcessExitReasons(null, 0, 1);
        if (ends.isEmpty() || ends.get(0).getImportance() > RunningAppProcessInfo.IMPORTANCE_VISIBLE) {
            return null;
        }
        ApplicationExitInfo last = ends.get(0);
        return switch (last.getReason()) {
            case ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE -> "an error, " + last.getDescription();
            case ApplicationExitInfo.REASON_ANR -> "it did not answer for too long";
            case ApplicationExitInfo.REASON_LOW_MEMORY -> "the phone had no memory left";
            case ApplicationExitInfo.REASON_SIGNALED -> "the phone ended it (" + last.getStatus() + ")";
            case ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "the phone found that it used too much";
            default -> null;
        };
    }
}
