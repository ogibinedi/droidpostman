package com.icl.droidpostman.presentation.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

/** Shared view factory and design tokens so every screen looks consistent and stays concise. */
public final class Ui {
    public static final int ACCENT = 0xFFD84E1B;
    public static final int ACCENT_BRIGHT = 0xFFFF6C37;
    public static final int ACCENT_SOFT = 0xFFFFF0E9;
    public static final int HEADER = 0xFF1E2430;
    public static final int HEADER_CHIP = 0xFF2D3546;
    public static final int BG = 0xFFF3F5F8;
    public static final int CARD = 0xFFFFFFFF;
    public static final int SURFACE = 0xFFF8FAFC;
    public static final int CODE_BG = 0xFFFFFFFF;
    public static final int CODE_TEXT = 0xFF1E2430;
    public static final int TEXT = 0xFF1E2430;
    public static final int MUTED = 0xFF4B5563;
    public static final int LINE = 0xFFE2E7EE;
    public static final int OK = 0xFF166534;
    public static final int OK_SOFT = 0xFFDCFCE7;
    public static final int WARN = 0xFF9A3412;
    public static final int WARN_SOFT = 0xFFFFEDD5;
    public static final int INFO = 0xFF1D4ED8;
    public static final int INFO_SOFT = 0xFFDBEAFE;
    public static final int ERR = 0xFF991B1B;
    public static final int ERR_SOFT = 0xFFFEE2E2;

    private Ui() {}

    public static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static void pad(View v, int dp) {
        int p = dp(v.getContext(), dp);
        v.setPadding(p, p, p, p);
    }

    public static void pad(View v, int hDp, int vDp) {
        int h = dp(v.getContext(), hDp);
        int vert = dp(v.getContext(), vDp);
        v.setPadding(h, vert, h, vert);
    }

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setBaselineAligned(false);
        return l;
    }

    public static LinearLayout card(Context c) {
        LinearLayout l = column(c);
        l.setBackground(rounded(c, CARD, LINE, 10));
        pad(l, 12);
        return l;
    }

    public static LinearLayout.LayoutParams weight(float w) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w);
    }

    public static LinearLayout.LayoutParams weight(Context c, float w, int marginDp) {
        return weight(c, w, marginDp, 0, marginDp, 0);
    }

    public static LinearLayout.LayoutParams weight(Context c, float w, int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = weight(w);
        lp.setMargins(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
        return lp;
    }

    public static LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    public static LinearLayout.LayoutParams fill() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    public static LinearLayout.LayoutParams fillWithTop(Context c, int topDp) {
        LinearLayout.LayoutParams lp = fill();
        lp.topMargin = dp(c, topDp);
        return lp;
    }

    public static TextView text(Context c, CharSequence s, int sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    public static TextView bold(Context c, CharSequence s, int sp, int color) {
        TextView t = text(c, s, sp, color);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    public static TextView badge(Context c, CharSequence s, int fg, int bg) {
        TextView t = bold(c, s, 11, fg);
        t.setBackground(rounded(c, bg, 0, 6));
        pad(t, 8, 3);
        t.setSingleLine();
        return t;
    }

    public static TextView mono(Context c, int sp) {
        TextView t = text(c, "", sp, CODE_TEXT);
        t.setTypeface(Typeface.MONOSPACE);
        t.setTextIsSelectable(true);
        t.setLineSpacing(0, 1.25f);
        return t;
    }

    public static EditText input(Context c, String hint) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setTextSize(14);
        e.setSingleLine();
        e.setTextColor(TEXT);
        e.setHintTextColor(0xFF6B7280);
        e.setBackground(rounded(c, SURFACE, LINE, 8));
        pad(e, 10, 9);
        return e;
    }

    public static GradientDrawable rounded(Context c, int fill, int stroke, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, radiusDp));
        if (stroke != 0) g.setStroke(dp(c, 1), stroke);
        return g;
    }

    public static RippleDrawable ripple(Context c, int fill, int stroke, int radiusDp, int rippleColor) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), rounded(c, fill, stroke, radiusDp), null);
    }

    public static Button button(Context c, String label, boolean filled, View.OnClickListener l) {
        return makeButton(c, label, 13, 44, 12, 10,
                filled ? 0xFFFFFFFF : ACCENT,
                filled ? ACCENT : CARD,
                filled ? 0 : ACCENT,
                filled ? 0x33FFFFFF : 0x22D84E1B, l);
    }

    public static Button subtleButton(Context c, String label, View.OnClickListener l) {
        return makeButton(c, label, 12, 40, 10, 8,
                TEXT, SURFACE, LINE, 0x1A1E2430, l);
    }

    private static Button makeButton(Context c, String label, int textSp, int minHeightDp,
                                     int padHDp, int padVDp, int textColor, int fill,
                                     int stroke, int rippleColor, View.OnClickListener l) {
        Button b = new Button(c, null, android.R.attr.borderlessButtonStyle);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(textSp);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(textColor);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setIncludeFontPadding(true);
        b.setStateListAnimator(null);
        b.setElevation(0);
        b.setOutlineProvider(null);
        b.setBackground(ripple(c, fill, stroke, 8, rippleColor));
        b.setMinHeight(dp(c, minHeightDp));
        b.setMinimumHeight(dp(c, minHeightDp));
        b.setMinWidth(0);
        b.setMinimumWidth(dp(c, 52));
        pad(b, padHDp, padVDp);
        b.setOnClickListener(l);
        return b;
    }

    public static TextView chip(Context c, String label, View.OnClickListener l) {
        TextView t = bold(c, label, 12, 0xFFFFFFFF);
        t.setBackground(ripple(c, HEADER_CHIP, 0xFF3E485C, 8, 0x33FFFFFF));
        pad(t, 10, 6);
        t.setOnClickListener(l);
        return t;
    }

    public static Spinner spinner(Context c, String[] items) {
        Spinner s = new Spinner(c);
        ArrayAdapter<String> a = new ArrayAdapter<>(c, android.R.layout.simple_spinner_item, items);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a);
        s.setBackground(rounded(c, SURFACE, LINE, 8));
        pad(s, 6, 4);
        s.setMinimumHeight(dp(c, 40));
        return s;
    }

    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(LINE);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 1)));
        return v;
    }

    /** GPU-accelerated directional fade+slide entrance for tab content switches. */
    public static void animateTabEnter(View view, int direction) {
        if (view == null) return;
        view.animate().cancel();
        float shift = direction == 0 ? 0f : direction * dp(view.getContext(), 14);
        view.setAlpha(0f);
        view.setTranslationX(shift);
        view.animate()
                .alpha(1f)
                .translationX(0f)
                .setDuration(190)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(2.1f))
                .start();
    }

    public static int methodColor(String m) {
        switch (m) {
            case "GET": return OK;
            case "POST": return WARN;
            case "PUT": case "PATCH": return INFO;
            case "DELETE": return ERR;
            default: return MUTED;
        }
    }

    public static int methodBg(String m) {
        switch (m) {
            case "GET": return OK_SOFT;
            case "POST": return WARN_SOFT;
            case "PUT": case "PATCH": return INFO_SOFT;
            case "DELETE": return ERR_SOFT;
            default: return SURFACE;
        }
    }

    public static int statusColor(int code) {
        if (code >= 200 && code < 300) return OK;
        if (code >= 300 && code < 400) return WARN;
        return ERR;
    }

    public static int statusBg(int code) {
        if (code >= 200 && code < 300) return OK_SOFT;
        if (code >= 300 && code < 400) return WARN_SOFT;
        return ERR_SOFT;
    }

    public static View requestRow(Context c, String method, String title, String subtitle,
                                  View.OnClickListener onClick, View.OnClickListener onDelete) {
        return requestRow(c, method, title, subtitle, onClick, null, onDelete);
    }

    /** A tappable list row: [METHOD] title / subtitle, optional duplicate and delete actions. */
    public static View requestRow(Context c, String method, String title, String subtitle,
                                  View.OnClickListener onClick, View.OnClickListener onDuplicate,
                                  View.OnClickListener onDelete) {
        LinearLayout row = row(c);
        row.setBackground(ripple(c, CARD, 0, 0, 0x121E2430));
        pad(row, 12, 10);
        row.setOnClickListener(onClick);

        TextView m = badge(c, method, methodColor(method), methodBg(method));
        m.setMinWidth(dp(c, 60));
        m.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams mlp = wrap();
        mlp.rightMargin = dp(c, 10);
        row.addView(m, mlp);

        LinearLayout col = column(c);
        TextView t = text(c, title, 14, TEXT);
        t.setSingleLine();
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(t);
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sub = text(c, subtitle, 11, MUTED);
            sub.setSingleLine();
            sub.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            col.addView(sub);
        }
        row.addView(col, weight(1));

        if (onDuplicate != null) {
            TextView dup = bold(c, "Dup", 11, INFO);
            pad(dup, 8, 6);
            dup.setBackground(ripple(c, 0x00000000, 0, 8, 0x1A1D4ED8));
            dup.setOnClickListener(onDuplicate);
            row.addView(dup);
        }
        if (onDelete != null) {
            TextView x = bold(c, "✕", 14, MUTED);
            pad(x, 10, 6);
            x.setBackground(ripple(c, 0x00000000, 0, 8, 0x1A991B1B));
            x.setOnClickListener(onDelete);
            row.addView(x);
        }
        return row;
    }
}
