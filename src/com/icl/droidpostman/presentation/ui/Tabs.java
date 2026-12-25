package com.icl.droidpostman.presentation.ui;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/** Horizontal tab bar with a smooth sliding indicator bar and animated label transitions. */
public final class Tabs extends FrameLayout {
    public interface OnSelect {
        void onSelect(int index);
    }

    private final List<TextView> labels = new ArrayList<>();
    private final View indicator;
    private final OnSelect listener;
    private final DecelerateInterpolator ease = new DecelerateInterpolator(2.2f);
    private final ArgbEvaluator argb = new ArgbEvaluator();
    private int selectedIndex = -1;

    public Tabs(Context c, String[] names, OnSelect listener) {
        this(c, names, false, listener);
    }

    public Tabs(Context c, String[] names, boolean barOnTop, OnSelect listener) {
        super(c);
        this.listener = listener;
        setBackgroundColor(Ui.CARD);

        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            TextView t = Ui.text(c, names[i], barOnTop ? 12 : 13, Ui.MUTED);
            t.setGravity(Gravity.CENTER);
            t.setSingleLine();
            t.setBackground(Ui.ripple(c, 0x00000000, 0, 0, 0x14D84E1B));
            t.setPadding(Ui.dp(c, 4), Ui.dp(c, 12), Ui.dp(c, 4), Ui.dp(c, 12));
            t.setOnClickListener(v -> select(index, true));
            labels.add(t);
            row.addView(t, Ui.weight(1));
        }
        addView(row, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        indicator = new View(c);
        indicator.setBackground(Ui.rounded(c, Ui.ACCENT, 0, 2));
        LayoutParams indLp = new LayoutParams(0, Ui.dp(c, 3), barOnTop ? Gravity.TOP : Gravity.BOTTOM);
        addView(indicator, indLp);
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0 && selectedIndex >= 0) positionIndicator(selectedIndex, false);
    }

    public void select(int index, boolean notify) {
        if (labels.isEmpty()) return;
        int clamped = Math.max(0, Math.min(index, labels.size() - 1));
        boolean changed = clamped != selectedIndex;
        boolean animate = selectedIndex >= 0 && changed;
        int prev = selectedIndex;
        selectedIndex = clamped;

        for (int i = 0; i < labels.size(); i++) {
            TextView tv = labels.get(i);
            boolean on = i == clamped;
            tv.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            int targetColor = on ? Ui.ACCENT : Ui.MUTED;
            if (animate && (i == clamped || i == prev)) {
                int startColor = tv.getCurrentTextColor();
                ValueAnimator anim = ValueAnimator.ofObject(argb, startColor, targetColor);
                anim.setDuration(170);
                anim.setInterpolator(ease);
                anim.addUpdateListener(a -> tv.setTextColor((int) a.getAnimatedValue()));
                anim.start();
            } else {
                tv.setTextColor(targetColor);
            }
        }
        positionIndicator(clamped, animate);
        if (notify) listener.onSelect(clamped);
    }

    private void positionIndicator(int index, boolean animate) {
        int count = labels.size();
        int width = getWidth();
        if (count == 0 || width <= 0) {
            post(() -> positionIndicator(selectedIndex, false));
            return;
        }
        int cellW = width / count;
        LayoutParams lp = (LayoutParams) indicator.getLayoutParams();
        if (lp.width != cellW) {
            lp.width = cellW;
            indicator.setLayoutParams(lp);
        }
        float targetX = index * cellW;
        indicator.animate().cancel();
        if (animate) {
            indicator.animate()
                    .translationX(targetX)
                    .setDuration(210)
                    .setInterpolator(ease)
                    .start();
        } else {
            indicator.setTranslationX(targetX);
        }
    }
}
