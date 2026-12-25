package com.icl.droidpostman.presentation.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.icl.droidpostman.BuildConfig;

public final class Dialogs {
    public interface OnText {
        void accept(String text);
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

    public interface OnPick {
        void onPick(int index);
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

    public static void about(Context c) {
        LinearLayout box = Ui.column(c);
        Ui.pad(box, 20);
        box.addView(Ui.bold(c, "DroidPostman", 20, Ui.TEXT));
        TextView tagline = Ui.text(c, "Lightweight REST API client for Android", 13, Ui.MUTED);
        tagline.setPadding(0, Ui.dp(c, 2), 0, Ui.dp(c, 14));
        box.addView(tagline);
        box.addView(Ui.divider(c));
        box.addView(metaRow(c, "Version", BuildConfig.VERSION_NAME + " (build " + BuildConfig.VERSION_CODE + ")"));
        box.addView(metaRow(c, "Build Date", BuildConfig.BUILD_DATE));
        box.addView(metaRow(c, "Package", BuildConfig.APPLICATION_ID));
        box.addView(metaRow(c, "Author", BuildConfig.AUTHOR));
        box.addView(metaRow(c, "License", BuildConfig.LICENSE + " License"));
        box.addView(Ui.divider(c));
        TextView note = Ui.text(c,
                "Built with pure Java, Clean Architecture, and Android SDK tools (no third-party libraries).",
                12, Ui.MUTED);
        note.setPadding(0, Ui.dp(c, 12), 0, 0);
        box.addView(note);

        new AlertDialog.Builder(c)
                .setView(box)
                .setPositiveButton("Close", null)
                .setNeutralButton("MIT License", (d, w) -> showLicense(c))
                .show();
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
        Ui.pad(r, 0, 6);
        TextView k = Ui.text(c, label, 13, Ui.MUTED);
        k.setMinWidth(Ui.dp(c, 92));
        TextView v = Ui.bold(c, value, 13, Ui.TEXT);
        v.setTextIsSelectable(true);
        r.addView(k);
        r.addView(v, Ui.weight(1));
        return r;
    }
}
