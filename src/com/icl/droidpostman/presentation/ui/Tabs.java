package com.icl.droidpostman.presentation.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

public final class Tabs extends LinearLayout {
    public interface OnSelect {
        void onSelect(int index);
    }

    private final List<TextView> labels = new ArrayList<>();
    private final List<View> bars = new ArrayList<>();
    private final OnSelect listener;
    private final boolean barOnTop;

    public Tabs(Context c, String[] names, OnSelect listener) {
        this(c, names, false, listener);
    }

    public Tabs(Context c, String[] names, boolean barOnTop, OnSelect listener) {
        super(c);
        this.listener = listener;
        this.barOnTop = barOnTop;
        setOrientation(HORIZONTAL);
        setBackgroundColor(Ui.CARD);
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            LinearLayout cell = Ui.column(c);
            cell.setBackground(Ui.ripple(c, Ui.CARD, 0, 0, 0x14D84E1B));
            TextView t = Ui.text(c, names[i], barOnTop ? 12 : 13, Ui.MUTED);
            t.setGravity(Gravity.CENTER);
            t.setSingleLine();
            t.setPadding(Ui.dp(c, 4), Ui.dp(c, 11), Ui.dp(c, 4), Ui.dp(c, 11));
            View bar = new View(c);
            LayoutParams barLp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 3));
            LayoutParams txtLp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (barOnTop) {
                cell.addView(bar, barLp);
                cell.addView(t, txtLp);
            } else {
                cell.addView(t, txtLp);
                cell.addView(bar, barLp);
            }
            cell.setOnClickListener(v -> select(index, true));
            labels.add(t);
            bars.add(bar);
            addView(cell, Ui.weight(1));
        }
    }

    public void select(int index, boolean notify) {
        for (int i = 0; i < labels.size(); i++) {
            boolean on = i == index;
            labels.get(i).setTextColor(on ? Ui.ACCENT : Ui.MUTED);
            labels.get(i).setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            bars.get(i).setBackgroundColor(on ? Ui.ACCENT : 0x00000000);
        }
        if (notify) listener.onSelect(index);
    }
}
