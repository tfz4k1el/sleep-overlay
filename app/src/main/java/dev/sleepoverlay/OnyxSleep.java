package dev.sleepoverlay;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.PowerManager;

import java.io.File;

/**
 * Hands a picture to Boox firmware as its fixed sleep screen via the Onyx screensaver broadcast.
 * Once set, Boox's ImageDream reads the file in place on each sleep.
 */
final class OnyxSleep {
    static final String SYSTEM_APP = "com.onyx";
    private static final String ACTION = "onyx.action.SCREENSAVER";
    private static final int TYPE_SLEEP = 16;
    static final long MAX_BYTES = 10L * 1024 * 1024;

    private OnyxSleep() {}

    static boolean present(Context c) {
        try {
            c.getPackageManager().getPackageInfo(SYSTEM_APP, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    static boolean apply(Context c, File picture) {
        if (!present(c) || picture == null || !picture.isFile() || picture.length() > MAX_BYTES) {
            return false;
        }
        PowerManager power = c.getSystemService(PowerManager.class);
        if (power != null && !power.isInteractive()) {
            return false;
        }
        c.sendBroadcast(new Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE, Uri.fromFile(picture)));
        c.sendBroadcast(new Intent(ACTION)
                .putExtra("type", TYPE_SLEEP)
                .putExtra("file", picture.getAbsolutePath())
                .putExtra("show_result_hint", false));
        return true;
    }
}
