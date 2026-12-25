package com.icl.droidpostman.presentation;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.icl.droidpostman.di.AppContainer;
import com.icl.droidpostman.domain.model.ApiRequest;
import com.icl.droidpostman.domain.model.Environment;
import com.icl.droidpostman.presentation.ui.Dialogs;
import com.icl.droidpostman.presentation.ui.Tabs;
import com.icl.droidpostman.presentation.ui.Ui;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity implements FilePickerHost {
    private static final int REQ_PICK_ATTACHMENT = 101;
    private static final int REQ_OPEN_JSON = 102;
    private static final int REQ_SAVE_JSON = 103;
    private static final String KEY_TAB = "active_tab";

    private AppContainer app;
    private RequestScreen requestScreen;
    private FrameLayout content;
    private Screen[] screens;
    private Tabs nav;
    private TextView envChip;
    private int activeTab = -1;

    private OnFilePicked pendingAttachment;
    private OnTextRead pendingJsonRead;
    private byte[] pendingBytesWrite;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        installCrashRecorder();
        app = new AppContainer(this);

        // Top app bar
        LinearLayout header = Ui.row(this);
        header.setBackgroundColor(Ui.HEADER);
        Ui.pad(header, 14, 12);

        TextView dot = Ui.bold(this, "●", 14, Ui.ACCENT_BRIGHT);
        dot.setPadding(0, 0, Ui.dp(this, 6), 0);
        header.addView(dot, Ui.wrap());
        header.addView(Ui.bold(this, "DroidPostman", 17, 0xFFFFFFFF), Ui.weight(1));

        envChip = Ui.chip(this, "Env: none", v -> nav.select(3, true));
        LinearLayout.LayoutParams envLp = Ui.wrap();
        envLp.rightMargin = Ui.dp(this, 8);
        header.addView(envChip, envLp);

        header.addView(Ui.chip(this, "About", v -> Dialogs.about(this, app)), Ui.wrap());

        requestScreen = new RequestScreen(this, app, this, this::updateEnvChip);
        screens = new Screen[]{
                requestScreen,
                new CollectionsScreen(this, app, this, r -> open(requestScreen, r), this::updateEnvChip),
                new HistoryScreen(this, app, r -> open(requestScreen, r)),
                new EnvironmentScreen(this, app, this, this::updateEnvChip)};

        content = new FrameLayout(this);
        content.setBackgroundColor(Ui.BG);
        for (Screen s : screens) {
            View v = s.view();
            v.setVisibility(View.GONE);
            content.addView(v, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        nav = new Tabs(this, new String[]{"Request", "Collections", "History", "Env"}, true, this::show);

        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(header, Ui.fill());
        root.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(Ui.divider(this));
        root.addView(nav, Ui.fill());
        setContentView(root);
        try {
            ApiRequest draft = app.drafts.load();
            if (draft != null) requestScreen.load(draft);
        } catch (Exception ignored) {
            // start with a clean request if draft restore fails
        }
        updateEnvChip();
        int tab = state != null ? state.getInt(KEY_TAB, 0) : 0;
        if (tab < 0 || tab >= screens.length) tab = 0;
        nav.select(tab, true);
        showLastCrashIfAny();
    }

    private File crashFile() {
        return new File(getFilesDir(), "last_crash.txt");
    }

    private void installCrashRecorder() {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try (FileOutputStream fos = new FileOutputStream(crashFile())) {
                StringWriter sw = new StringWriter();
                e.printStackTrace(new PrintWriter(sw));
                fos.write(sw.toString().getBytes(StandardCharsets.UTF_8));
            } catch (Exception ignored) {
                // ignore write failure during crash
            }
            if (prev != null) prev.uncaughtException(t, e);
        });
    }

    private void showLastCrashIfAny() {
        File f = crashFile();
        if (!f.exists()) return;
        String trace;
        try (FileInputStream fis = new FileInputStream(f)) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = fis.read(buf)) > 0) bos.write(buf, 0, n);
            trace = bos.toString("UTF-8");
        } catch (Exception e) {
            f.delete();
            return;
        }
        f.delete();
        if (trace.trim().isEmpty()) return;
        TextView tv = Ui.text(this, trace, 10, Ui.TEXT);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setTextIsSelectable(true);
        Ui.pad(tv, 12);
        ScrollView sv = new ScrollView(this);
        sv.addView(tv);
        new AlertDialog.Builder(this)
                .setTitle("Previous crash log")
                .setView(sv)
                .setPositiveButton("Close", null)
                .setNeutralButton("Copy", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(ClipData.newPlainText("crash", trace));
                    Toast.makeText(this, "Crash log copied", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    @Override protected void onPause() {
        super.onPause();
        if (app != null && requestScreen != null) {
            app.drafts.save(requestScreen.snapshot());
        }
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_TAB, activeTab);
        if (app != null && requestScreen != null) {
            app.drafts.save(requestScreen.snapshot());
        }
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        if (requestScreen != null) requestScreen.destroy();
        if (app != null) app.io.shutdown();
    }

    private void updateEnvChip() {
        Environment e = app.environments.active();
        envChip.setText(e == null ? "Env: none" : "Env: " + e.name);
        envChip.setTextColor(e == null ? 0xFFCBD5E1 : Ui.ACCENT_BRIGHT);
    }

    private void open(RequestScreen request, ApiRequest r) {
        request.load(r);
        nav.select(0, true);
    }

    private void show(int index) {
        int prev = activeTab;
        activeTab = index;
        for (int i = 0; i < screens.length; i++) {
            screens[i].view().setVisibility(i == index ? View.VISIBLE : View.GONE);
        }
        screens[index].onShow();
        if (prev >= 0 && prev != index) {
            Ui.animateTabEnter(screens[index].view(), index > prev ? 1 : -1);
        }
    }

    @Override public void pickAttachment(OnFilePicked callback) {
        pendingAttachment = callback;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, REQ_PICK_ATTACHMENT);
    }

    @Override public void openJsonFile(OnTextRead callback) {
        pendingJsonRead = callback;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, REQ_OPEN_JSON);
    }

    @Override public void saveFile(String suggestedName, String content, String mimeType) {
        saveBytes(suggestedName, content.getBytes(StandardCharsets.UTF_8), mimeType);
    }

    @Override public void saveBytes(String suggestedName, byte[] content, String mimeType) {
        pendingBytesWrite = content;
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(mimeType);
        i.putExtra(Intent.EXTRA_TITLE, suggestedName);
        startActivityForResult(i, REQ_SAVE_JSON);
    }

    @Override protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();

        if (req == REQ_PICK_ATTACHMENT && pendingAttachment != null) {
            OnFilePicked cb = pendingAttachment;
            pendingAttachment = null;
            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (SecurityException ignored) {
                // provider does not support persistable permission
            }
            cb.onPicked(uri.toString(), displayName(uri));
        } else if (req == REQ_OPEN_JSON && pendingJsonRead != null) {
            OnTextRead cb = pendingJsonRead;
            pendingJsonRead = null;
            try {
                cb.onRead(readUri(uri));
            } catch (Exception e) {
                Toast.makeText(this, "Cannot read file: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        } else if (req == REQ_SAVE_JSON && pendingBytesWrite != null) {
            byte[] bytes = pendingBytesWrite;
            pendingBytesWrite = null;
            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                if (os == null) throw new IllegalStateException("Cannot open output stream");
                os.write(bytes);
                Toast.makeText(this, "File saved", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "Export failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }
    }

    private String readUri(Uri uri) throws Exception {
        try (InputStream is = getContentResolver().openInputStream(uri)) {
            if (is == null) throw new IllegalStateException("Cannot open file");
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toString("UTF-8");
        }
    }

    private String displayName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                String n = c.getString(0);
                if (n != null && !n.isEmpty()) return n;
            }
        } catch (Exception ignored) {
            // fall through to URI segment
        }
        String seg = uri.getLastPathSegment();
        return seg != null ? seg : "file";
    }
}
