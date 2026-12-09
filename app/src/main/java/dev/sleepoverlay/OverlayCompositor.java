package dev.sleepoverlay;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AtomicFile;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Picks overlay PNGs, composites them onto a screen bitmap, and writes the sleep PNG atomically. */
final class OverlayCompositor {
    private static final Random RNG = new Random();
    private volatile File lastPicked;

    static List<File> listOverlayPngs(String folderPath) {
        List<File> out = new ArrayList<>();
        File dir = new File(folderPath);
        File[] files = dir.listFiles();
        if (files == null) return out;
        for (File f : files) {
            if (f.isFile() && f.getName().toLowerCase(Locale.ROOT).endsWith(".png")) {
                out.add(f);
            }
        }
        Collections.sort(out, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        return out;
    }

    File pickOverlay(OverlayConfig cfg) {
        String specific = cfg.selectedFile();
        if (!specific.isEmpty()) {
            File f = new File(specific);
            if (f.isFile()) {
                lastPicked = f;
                return f;
            }
        }
        List<File> all = listOverlayPngs(cfg.overlayFolder());
        if (all.isEmpty()) return null;
        if (all.size() == 1) {
            lastPicked = all.get(0);
            return lastPicked;
        }
        List<File> candidates = new ArrayList<>(all.size());
        for (File f : all) {
            if (!f.equals(lastPicked)) candidates.add(f);
        }
        if (candidates.isEmpty()) candidates = all;
        lastPicked = candidates.get(RNG.nextInt(candidates.size()));
        return lastPicked;
    }

    static String compositeAndSave(Context c, Bitmap screenCopy, File overlayFile, OverlayConfig cfg) {
        if (screenCopy == null) return "Screenshot bitmap null";
        if (overlayFile == null || !overlayFile.isFile()) {
            screenCopy.recycle();
            return "No overlay PNG found";
        }

        int w = screenCopy.getWidth();
        int h = screenCopy.getHeight();
        Bitmap overlay = decodeOverlay(overlayFile, w, h);
        if (overlay == null) {
            screenCopy.recycle();
            return "Failed to decode overlay: " + overlayFile.getName();
        }

        try {
            Canvas canvas = new Canvas(screenCopy);
            RectF dst = OverlayLayout.computeBounds(
                    overlay.getWidth(), overlay.getHeight(), w, h, cfg.fitMode()).toRectF();
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
            canvas.drawBitmap(overlay, null, dst, paint);
        } finally {
            overlay.recycle();
        }

        File outFile = new File(cfg.exportPath());
        File parent = outFile.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }

        AtomicFile atomic = new AtomicFile(outFile);
        FileOutputStream fos = null;
        try {
            fos = atomic.startWrite();
            if (!screenCopy.compress(Bitmap.CompressFormat.PNG, 100, fos)) {
                throw new IOException("PNG compress returned false");
            }
            atomic.finishWrite(fos);
        } catch (Exception e) {
            if (fos != null) atomic.failWrite(fos);
            return "Save failed: " + e.getMessage();
        } finally {
            screenCopy.recycle();
        }

        if (!outFile.getAbsolutePath().equals(cfg.appliedPath())) {
            if (OnyxSleep.apply(c, outFile)) {
                cfg.setAppliedPath(outFile.getAbsolutePath());
            }
        }
        return "OK: " + overlayFile.getName();
    }

    private static Bitmap decodeOverlay(File f, int targetW, int targetH) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getAbsolutePath(), bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

        int sample = 1;
        while (bounds.outWidth / (sample * 2) >= targetW && bounds.outHeight / (sample * 2) >= targetH) {
            sample *= 2;
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        return BitmapFactory.decodeFile(f.getAbsolutePath(), opts);
    }
}
