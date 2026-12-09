package dev.sleepoverlay;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Environment;

import java.io.File;
import java.io.IOException;

/** Persistent configuration and status for Sleep Overlay. */
final class OverlayConfig {
    private static final String PREFS = "sleep_overlay_prefs";
    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_FIT_MODE = "fit_mode";
    private static final String KEY_OVERLAY_FOLDER = "overlay_folder";
    private static final String KEY_SELECTED_FILE = "selected_file";
    private static final String KEY_EXPORT_PATH = "export_path";
    private static final String KEY_APPLIED_PATH = "applied_path";
    private static final String KEY_LAST_STATUS = "last_status";
    private static final String KEY_LAST_TIME = "last_time";

    static final String DEFAULT_OVERLAY_FOLDER =
            new File(Environment.getExternalStorageDirectory(), "SleepOverlay").getAbsolutePath();
    static final String DEFAULT_EXPORT_PATH =
            new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "sleep_overlay.png").getAbsolutePath();
    static final long DEBOUNCE_MS = 900L;
    static final long MIN_SCREENSHOT_INTERVAL_MS = 1100L;

    private final SharedPreferences prefs;

    OverlayConfig(Context c) {
        this.prefs = c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static void ensureFolderReady(String folderPath) {
        if (folderPath == null || folderPath.trim().isEmpty()) return;
        File dir = new File(folderPath.trim());
        if (!dir.exists()) {
            dir.mkdirs();
        }
        if (dir.isDirectory()) {
            File nomedia = new File(dir, ".nomedia");
            if (!nomedia.exists()) {
                try {
                    nomedia.createNewFile();
                } catch (IOException ignored) {}
            }
        }
    }

    boolean isEnabled() {
        return prefs.getBoolean(KEY_ENABLED, true);
    }

    void setEnabled(boolean v) {
        prefs.edit().putBoolean(KEY_ENABLED, v).apply();
    }

    OverlayLayout.FitMode fitMode() {
        return OverlayLayout.FitMode.fromKey(prefs.getString(KEY_FIT_MODE, OverlayLayout.FitMode.FILL.key));
    }

    void setFitMode(OverlayLayout.FitMode mode) {
        prefs.edit().putString(KEY_FIT_MODE, mode.key).apply();
    }

    String overlayFolder() {
        String s = prefs.getString(KEY_OVERLAY_FOLDER, DEFAULT_OVERLAY_FOLDER);
        return (s == null || s.trim().isEmpty()) ? DEFAULT_OVERLAY_FOLDER : s.trim();
    }

    void setOverlayFolder(String path) {
        prefs.edit().putString(KEY_OVERLAY_FOLDER, path == null ? "" : path.trim()).apply();
    }

    String selectedFile() {
        String s = prefs.getString(KEY_SELECTED_FILE, "");
        return s == null ? "" : s.trim();
    }

    void setSelectedFile(String path) {
        prefs.edit().putString(KEY_SELECTED_FILE, path == null ? "" : path.trim()).apply();
    }

    String exportPath() {
        String s = prefs.getString(KEY_EXPORT_PATH, DEFAULT_EXPORT_PATH);
        return (s == null || s.trim().isEmpty()) ? DEFAULT_EXPORT_PATH : s.trim();
    }

    void setExportPath(String path) {
        prefs.edit().putString(KEY_EXPORT_PATH, path == null ? "" : path.trim()).apply();
    }

    String appliedPath() {
        return prefs.getString(KEY_APPLIED_PATH, "");
    }

    void setAppliedPath(String path) {
        prefs.edit().putString(KEY_APPLIED_PATH, path == null ? "" : path).apply();
    }

    String lastStatus() {
        return prefs.getString(KEY_LAST_STATUS, "Idle");
    }

    long lastTime() {
        return prefs.getLong(KEY_LAST_TIME, 0L);
    }

    void recordStatus(String status) {
        prefs.edit()
                .putString(KEY_LAST_STATUS, status)
                .putLong(KEY_LAST_TIME, System.currentTimeMillis())
                .apply();
    }
}
