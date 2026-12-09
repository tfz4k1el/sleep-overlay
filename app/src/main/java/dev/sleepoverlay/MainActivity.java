package dev.sleepoverlay;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Minimal e-ink settings and status screen for Global Sleep Overlay. */
public final class MainActivity extends Activity {
    private static final int REQ_PICK_PNG = 1001;

    private OverlayConfig cfg;
    private LinearLayout root;
    private Bitmap previewBitmap;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        cfg = new OverlayConfig(this);
        OverlayConfig.ensureFolderReady(cfg.overlayFolder());
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.WHITE);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = dp(20);
        root.setPadding(p, p, p, p);
        scroll.addView(root);
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        OverlayConfig.ensureFolderReady(cfg.overlayFolder());
        render();
    }

    @Override
    protected void onDestroy() {
        recyclePreview();
        super.onDestroy();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_PNG && resultCode == RESULT_OK && data != null && data.getData() != null) {
            importPng(data.getData());
        }
    }

    private void render() {
        recyclePreview();
        root.removeAllViews();

        boolean hasFiles = Environment.isExternalStorageManager();
        boolean hasService = SleepOverlayService.instance != null;

        addHeading("Global Sleep Overlay", 22);
        String summary = (cfg.isEnabled() ? "Enabled" : "Paused")
                + "  •  Service: " + (hasService ? "Running" : "Off")
                + "  •  Storage: " + (hasFiles ? "Granted" : "Needed");
        addMuted(summary, 14, 4, 14);

        if (!hasFiles || !hasService) {
            LinearLayout setup = box();
            addSectionLabel(setup, "Setup required");
            if (!hasFiles) {
                setup.addView(actionButton("Grant All Files Access", () -> {
                    Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                            Uri.parse("package:" + getPackageName()));
                    startActivity(i);
                }));
            }
            if (!hasService) {
                setup.addView(actionButton("Enable Global Sleep Overlay Service", () ->
                        startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))));
            }
            root.addView(setup, marginBottom(14));
        }

        // Controls card
        LinearLayout controls = box();
        addSectionLabel(controls, "Overlay Behavior");
        controls.addView(actionButton(
                cfg.isEnabled() ? "Status: Enabled (Tap to Pause)" : "Status: Paused (Tap to Enable)",
                () -> {
                    cfg.setEnabled(!cfg.isEnabled());
                    render();
                }));

        controls.addView(actionButton(
                "Fit Mode: " + cfg.fitMode().label,
                () -> {
                    OverlayLayout.FitMode[] modes = OverlayLayout.FitMode.values();
                    int next = (cfg.fitMode().ordinal() + 1) % modes.length;
                    cfg.setFitMode(modes[next]);
                    triggerCaptureIfRunning();
                    render();
                }));
        root.addView(controls, marginBottom(14));

        // Overlay image selection card
        LinearLayout imagesCard = box();
        addSectionLabel(imagesCard, "Overlay PNGs (" + cfg.overlayFolder() + ")");
        List<File> pngs = OverlayCompositor.listOverlayPngs(cfg.overlayFolder());
        String selected = cfg.selectedFile();
        imagesCard.addView(choiceRow("Random from folder (" + pngs.size() + " PNGs)", selected.isEmpty(), () -> {
            cfg.setSelectedFile("");
            triggerCaptureIfRunning();
            render();
        }));
        for (File f : pngs) {
            boolean active = f.getAbsolutePath().equals(selected);
            imagesCard.addView(choiceRow(f.getName(), active, () -> {
                cfg.setSelectedFile(f.getAbsolutePath());
                triggerCaptureIfRunning();
                render();
            }));
        }
        imagesCard.addView(actionButton("Add Transparent PNG...", () -> {
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            pick.addCategory(Intent.CATEGORY_OPENABLE);
            pick.setType("image/png");
            startActivityForResult(pick, REQ_PICK_PNG);
        }));
        imagesCard.addView(actionButton("Change Overlay Folder...", this::promptOverlayFolder));
        root.addView(imagesCard, marginBottom(14));

        // Actions & preview card
        LinearLayout previewCard = box();
        addSectionLabel(previewCard, "Sleep Output (" + cfg.exportPath() + ")");
        String when = cfg.lastTime() > 0
                ? new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date(cfg.lastTime()))
                : "never";
        TextView st = makeText("Last update (" + when + "): " + cfg.lastStatus(), 13, false);
        st.setPadding(0, 0, 0, dp(10));
        previewCard.addView(st);

        previewCard.addView(actionButton("Capture & Apply Now", () -> {
            SleepOverlayService svc = SleepOverlayService.instance;
            if (svc == null) {
                Toast.makeText(this, "Enable the Accessibility service first", Toast.LENGTH_SHORT).show();
                return;
            }
            svc.triggerManualCapture(this::render);
        }));

        previewCard.addView(actionButton("Re-apply Current PNG to Boox", () -> {
            File out = new File(cfg.exportPath());
            if (!out.isFile()) {
                Toast.makeText(this, "No sleep_overlay.png generated yet", Toast.LENGTH_SHORT).show();
                return;
            }
            boolean ok = OnyxSleep.apply(this, out);
            if (ok) cfg.setAppliedPath(out.getAbsolutePath());
            Toast.makeText(this, ok ? "Applied to Boox sleep screen" : "Failed to apply", Toast.LENGTH_SHORT).show();
        }));

        File previewFile = new File(cfg.exportPath());
        if (previewFile.isFile()) {
            previewBitmap = decodePreview(previewFile);
            if (previewBitmap != null) {
                ImageView iv = new ImageView(this);
                iv.setImageBitmap(previewBitmap);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                iv.setBackgroundColor(Color.WHITE);
                iv.setPadding(dp(2), dp(2), dp(2), dp(2));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(180), dp(243));
                lp.gravity = Gravity.CENTER_HORIZONTAL;
                lp.topMargin = dp(8);
                previewCard.addView(iv, lp);
            }
        }
        root.addView(previewCard);
    }

    private void promptOverlayFolder() {
        EditText input = new EditText(this);
        input.setText(cfg.overlayFolder());
        input.setSingleLine(true);
        int pad = dp(16);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(pad, dp(8), pad, 0);
        wrap.addView(input, new LinearLayout.LayoutParams(-1, -2));

        new AlertDialog.Builder(this)
                .setTitle("Overlay PNG Folder")
                .setView(wrap)
                .setNegativeButton("Cancel", null)
                .setNeutralButton("Default", (d, w) -> applyFolder(OverlayConfig.DEFAULT_OVERLAY_FOLDER))
                .setPositiveButton("Save", (d, w) -> applyFolder(input.getText().toString()))
                .show();
    }

    private void applyFolder(String rawPath) {
        String clean = rawPath == null ? "" : rawPath.trim();
        if (clean.isEmpty()) return;
        OverlayConfig.ensureFolderReady(clean);
        cfg.setOverlayFolder(clean);
        cfg.setSelectedFile("");
        triggerCaptureIfRunning();
        render();
    }

    private void triggerCaptureIfRunning() {
        SleepOverlayService svc = SleepOverlayService.instance;
        if (svc != null && cfg.isEnabled()) {
            svc.triggerManualCapture(this::render);
        }
    }

    private void importPng(Uri uri) {
        try {
            String folder = cfg.overlayFolder();
            OverlayConfig.ensureFolderReady(folder);
            File dir = new File(folder);
            String name = resolveDisplayName(uri);
            File dst = new File(dir, name);
            if (dst.exists()) {
                String stem = name.endsWith(".png") ? name.substring(0, name.length() - 4) : name;
                dst = new File(dir, stem + "_" + System.currentTimeMillis() + ".png");
            }
            try (InputStream in = getContentResolver().openInputStream(uri);
                 FileOutputStream out = new FileOutputStream(dst)) {
                if (in == null) return;
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
            Toast.makeText(this, "Added " + dst.getName(), Toast.LENGTH_SHORT).show();
            triggerCaptureIfRunning();
            render();
        } catch (Exception e) {
            Toast.makeText(this, "Import failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private String resolveDisplayName(Uri uri) {
        String fallback = "overlay_" + System.currentTimeMillis() + ".png";
        try (Cursor c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                String raw = c.getString(0);
                if (raw != null && !raw.trim().isEmpty()) {
                    String clean = raw.trim().replaceAll("[\\\\/:*?\"<>|]", "_");
                    return clean.toLowerCase(Locale.ROOT).endsWith(".png") ? clean : clean + ".png";
                }
            }
        } catch (Exception ignored) {}
        return fallback;
    }

    private void recyclePreview() {
        if (previewBitmap != null && !previewBitmap.isRecycled()) {
            previewBitmap.recycle();
        }
        previewBitmap = null;
    }

    private static Bitmap decodePreview(File f) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = 4;
        return BitmapFactory.decodeFile(f.getAbsolutePath(), o);
    }

    private LinearLayout box() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        int p = dp(14);
        l.setPadding(p, p, p, p);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setStroke(dp(1), Color.BLACK);
        l.setBackground(bg);
        return l;
    }

    private void addHeading(String text, int sp) {
        TextView tv = makeText(text, sp, true);
        root.addView(tv);
    }

    private void addMuted(String text, int sp, int topDp, int bottomDp) {
        TextView tv = makeText(text, sp, false);
        tv.setPadding(0, dp(topDp), 0, dp(bottomDp));
        root.addView(tv);
    }

    private void addSectionLabel(LinearLayout parent, String text) {
        TextView tv = makeText(text, 15, true);
        tv.setPadding(0, 0, 0, dp(8));
        parent.addView(tv);
    }

    private Button actionButton(String text, Runnable onClick) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(text);
        b.setTextSize(14);
        b.setTextColor(Color.BLACK);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setStroke(dp(1), Color.BLACK);
        b.setBackground(bg);
        b.setPadding(dp(12), dp(10), dp(12), dp(10));
        b.setOnClickListener(v -> onClick.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(8);
        b.setLayoutParams(lp);
        return b;
    }

    private View choiceRow(String label, boolean selected, Runnable onClick) {
        TextView tv = makeText((selected ? "[x] " : "[ ] ") + label, 14, selected);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        tv.setPadding(dp(8), dp(8), dp(8), dp(8));
        tv.setOnClickListener(v -> onClick.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(4);
        tv.setLayoutParams(lp);
        return tv;
    }

    private TextView makeText(String text, int sp, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(sp);
        tv.setTextColor(Color.BLACK);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        return tv;
    }

    private LinearLayout.LayoutParams marginBottom(int bottomDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(bottomDp);
        return lp;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
