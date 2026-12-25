package com.icl.droidpostman.presentation.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.icl.droidpostman.BuildConfig;
import com.icl.droidpostman.data.ApkDownloader;
import com.icl.droidpostman.data.ApkFileProvider;
import com.icl.droidpostman.di.AppContainer;
import com.icl.droidpostman.domain.model.AppUpdate;
import com.icl.droidpostman.domain.usecase.VersionComparator;
import java.io.File;
import java.util.Locale;

public final class Dialogs {
    public interface OnText {
        void accept(String text);
    }

    public interface OnPick {
        void onPick(int index);
    }

    private static final String MIT_TEXT =
            "MIT License\n\n"
            + "Copyright (c) 2026 " + BuildConfig.AUTHOR + "\n\n"
            + "Permission is hereby granted, free of charge, to any person obtaining a copy "
            + "of this software and associated documentation files (the \"Software\"), to deal "
            + "in the Software without restriction, including without limitation the rights "
            + "to use, copy, modify, merge, publish, distribute, sublicense, and/or sell "
            + "copies of the Software, and to permit persons to whom the Software is "
            + "furnished to do so, subject to the following conditions:\n\n"
            + "The above copyright notice and this permission notice shall be included in all "
            + "copies or substantial portions of the Software.\n\n"
            + "THE SOFTWARE IS PROVIDED \"AS IS\", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR "
            + "IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, "
            + "FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE "
            + "AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER "
            + "LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, "
            + "OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE "
            + "SOFTWARE.";

    private Dialogs() {}

    public static void prompt(Context c, String title, String hint, String initial, OnText onOk) {
        final EditText e = Ui.input(c, hint);
        e.setText(initial);
        FrameLayout box = new FrameLayout(c);
        Ui.pad(box, 16);
        box.addView(e);
        custom(c, title, box, () -> {
            String s = e.getText().toString().trim();
            if (!s.isEmpty()) onOk.accept(s);
        });
    }

    public static void multiline(Context c, String title, String hint, String positive, OnText onOk) {
        final EditText e = Ui.input(c, hint);
        e.setSingleLine(false);
        e.setMinLines(6);
        e.setMaxLines(12);
        e.setGravity(Gravity.TOP | Gravity.START);
        e.setTypeface(Typeface.MONOSPACE);
        e.setTextSize(12);
        FrameLayout box = new FrameLayout(c);
        Ui.pad(box, 16);
        box.addView(e);
        new AlertDialog.Builder(c)
                .setTitle(title)
                .setView(box)
                .setPositiveButton(positive, (d, w) -> {
                    String s = e.getText().toString();
                    if (!s.trim().isEmpty()) onOk.accept(s);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    public static void choices(Context c, String title, String[] items, OnPick onPick) {
        new AlertDialog.Builder(c)
                .setTitle(title)
                .setItems(items, (d, which) -> onPick.onPick(which))
                .setNegativeButton("Cancel", null)
                .show();
    }

    public static void confirm(Context c, String message, Runnable onYes) {
        new AlertDialog.Builder(c)
                .setMessage(message)
                .setPositiveButton("Yes", (d, w) -> onYes.run())
                .setNegativeButton("Cancel", null)
                .show();
    }

    public static void custom(Context c, String title, View content, Runnable onOk) {
        ScrollView sv = new ScrollView(c);
        sv.addView(content);
        new AlertDialog.Builder(c)
                .setTitle(title)
                .setView(sv)
                .setPositiveButton("OK", (d, w) -> onOk.run())
                .setNegativeButton("Cancel", null)
                .show();
    }

    public static void about(Context c, AppContainer app) {
        Handler main = new Handler(Looper.getMainLooper());
        LinearLayout box = Ui.column(c);
        Ui.pad(box, 20);
        box.addView(Ui.bold(c, "DroidPostman", 20, Ui.TEXT));
        TextView tagline = Ui.text(c, "Lightweight REST API client for Android", 13, Ui.MUTED);
        tagline.setPadding(0, Ui.dp(c, 2), 0, Ui.dp(c, 12));
        box.addView(tagline);
        box.addView(Ui.divider(c));
        box.addView(metaRow(c, "Version", BuildConfig.VERSION_NAME + " (build " + BuildConfig.VERSION_CODE + ")"));
        box.addView(metaRow(c, "Build Date", BuildConfig.BUILD_DATE));
        box.addView(metaRow(c, "Package", BuildConfig.APPLICATION_ID));
        box.addView(metaRow(c, "Author", BuildConfig.AUTHOR));
        box.addView(metaRow(c, "License", BuildConfig.LICENSE + " License"));
        box.addView(Ui.divider(c));

        // Update checker panel
        LinearLayout updBox = Ui.column(c);
        updBox.setBackground(Ui.rounded(c, Ui.SURFACE, Ui.LINE, 8));
        Ui.pad(updBox, 12);
        TextView updStatus = Ui.text(c, "Check GitHub for newer app releases.", 12, Ui.MUTED);
        TextView updNotes = Ui.text(c, "", 11, Ui.TEXT);
        updNotes.setVisibility(View.GONE);
        updNotes.setPadding(0, Ui.dp(c, 6), 0, 0);

        final AppUpdate[] pendingUpdate = new AppUpdate[1];
        final File[] downloadedApk = new File[1];
        final Button[] updBtn = new Button[1];
        updBtn[0] = Ui.button(c, "Check for updates", true, v -> {
            if (downloadedApk[0] != null && downloadedApk[0].isFile()) {
                launchInstaller(c, downloadedApk[0]);
                return;
            }
            if (pendingUpdate[0] != null) {
                downloadAndInstall(c, app, main, pendingUpdate[0], updStatus, updBtn[0], downloadedApk);
                return;
            }
            checkForUpdates(app, main, updStatus, updNotes, updBtn[0], pendingUpdate);
        });
        updBox.addView(updStatus, Ui.fill());
        updBox.addView(updNotes, Ui.fill());
        updBox.addView(updBtn[0], Ui.fillWithTop(c, 8));
        box.addView(updBox, Ui.fillWithTop(c, 12));

        TextView note = Ui.text(c,
                "Built with pure Java, Clean Architecture, and Android SDK tools (no third-party libraries).",
                11, Ui.MUTED);
        note.setPadding(0, Ui.dp(c, 12), 0, 0);
        box.addView(note);

        ScrollView sv = new ScrollView(c);
        sv.addView(box);
        new AlertDialog.Builder(c)
                .setView(sv)
                .setPositiveButton("Close", null)
                .setNeutralButton("MIT License", (d, w) -> showLicense(c))
                .show();
    }

    private static void checkForUpdates(AppContainer app, Handler main, TextView status,
                                        TextView notes, Button btn, AppUpdate[] pending) {
        btn.setEnabled(false);
        btn.setText("Checking…");
        status.setTextColor(Ui.MUTED);
        status.setText("Contacting GitHub Releases…");
        notes.setVisibility(View.GONE);
        app.io.submit(() -> {
            try {
                AppUpdate latest = app.updateChecker.checkLatest();
                main.post(() -> {
                    btn.setEnabled(true);
                    if (latest == null) {
                        status.setTextColor(Ui.MUTED);
                        status.setText("No published APK release found.");
                        btn.setText("Check again");
                        return;
                    }
                    boolean newer = VersionComparator.isNewer(
                            latest.version, latest.buildCode,
                            BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE);
                    if (!newer) {
                        status.setTextColor(Ui.OK);
                        status.setText("Up to date (latest is " + latest.tag + ").");
                        btn.setText("Check again");
                        return;
                    }
                    pending[0] = latest;
                    String sizeText = latest.sizeBytes > 0
                            ? String.format(Locale.US, " · %.1f KB", latest.sizeBytes / 1024.0) : "";
                    String buildText = latest.buildCode > 0 ? "+" + latest.buildCode : "";
                    status.setTextColor(Ui.ACCENT);
                    status.setText("Update available: v" + latest.version + buildText + sizeText);
                    if (latest.releaseNotes != null && !latest.releaseNotes.isEmpty()) {
                        String snippet = latest.releaseNotes.length() > 260
                                ? latest.releaseNotes.substring(0, 260) + "…" : latest.releaseNotes;
                        notes.setText(snippet);
                        notes.setVisibility(View.VISIBLE);
                    }
                    btn.setText("Download & Install");
                });
            } catch (Exception e) {
                main.post(() -> {
                    btn.setEnabled(true);
                    btn.setText("Retry check");
                    status.setTextColor(Ui.ERR);
                    status.setText("Check failed: " + e.getMessage());
                });
            }
        });
    }

    private static void downloadAndInstall(Context c, AppContainer app, Handler main,
                                           AppUpdate update, TextView status, Button btn,
                                           File[] downloaded) {
        btn.setEnabled(false);
        btn.setText("Downloading…");
        status.setTextColor(Ui.INFO);
        status.setText("Downloading " + update.apkName + "…");
        File dest = ApkFileProvider.updateFile(c, update.apkName);
        app.io.submit(() -> {
            try {
                ApkDownloader.download(update.downloadUrl, dest, pct ->
                        main.post(() -> status.setText("Downloading " + update.apkName + "… " + pct + "%")));
                main.post(() -> {
                    downloaded[0] = dest;
                    btn.setEnabled(true);
                    btn.setText("Install update");
                    status.setTextColor(Ui.OK);
                    status.setText("Downloaded " + update.apkName + ". Ready to install.");
                    launchInstaller(c, dest);
                });
            } catch (Exception e) {
                main.post(() -> {
                    btn.setEnabled(true);
                    btn.setText("Retry download");
                    status.setTextColor(Ui.ERR);
                    status.setText("Download failed: " + e.getMessage());
                });
            }
        });
    }

    private static void launchInstaller(Context c, File apk) {
        if (!c.getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(c, "Allow DroidPostman to install unknown apps, then tap Install update.",
                    Toast.LENGTH_LONG).show();
            Intent settings = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + c.getPackageName()));
            settings.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(settings);
            return;
        }
        Uri uri = ApkFileProvider.uriFor(apk);
        Intent install = new Intent(Intent.ACTION_VIEW);
        install.setDataAndType(uri, "application/vnd.android.package-archive");
        install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            c.startActivity(install);
        } catch (Exception e) {
            Toast.makeText(c, "Cannot open installer: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private static void showLicense(Context c) {
        TextView t = Ui.text(c, MIT_TEXT, 12, Ui.TEXT);
        t.setTypeface(Typeface.MONOSPACE);
        t.setTextIsSelectable(true);
        Ui.pad(t, 16);
        ScrollView sv = new ScrollView(c);
        sv.addView(t);
        new AlertDialog.Builder(c)
                .setTitle("MIT License")
                .setView(sv)
                .setPositiveButton("Close", null)
                .show();
    }

    private static View metaRow(Context c, String label, String value) {
        LinearLayout r = Ui.row(c);
        Ui.pad(r, 0, 5);
        TextView k = Ui.text(c, label, 13, Ui.MUTED);
        k.setMinWidth(Ui.dp(c, 92));
        TextView v = Ui.bold(c, value, 13, Ui.TEXT);
        v.setTextIsSelectable(true);
        r.addView(k);
        r.addView(v, Ui.weight(1));
        return r;
    }
}
