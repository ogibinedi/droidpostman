package com.icl.droidpostman.presentation;

import android.content.Context;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.icl.droidpostman.di.AppContainer;
import com.icl.droidpostman.domain.model.Environment;
import com.icl.droidpostman.presentation.ui.Dialogs;
import com.icl.droidpostman.presentation.ui.KeyValueEditor;
import com.icl.droidpostman.presentation.ui.Ui;
import java.util.List;

final class EnvironmentScreen implements Screen {
    private final Context ctx;
    private final AppContainer app;
    private final Runnable onEnvChanged;
    private final ScrollView root;
    private final LinearLayout list;

    EnvironmentScreen(Context ctx, AppContainer app, Runnable onEnvChanged) {
        this.ctx = ctx;
        this.app = app;
        this.onEnvChanged = onEnvChanged;
        root = new ScrollView(ctx);
        root.setBackgroundColor(Ui.BG);
        LinearLayout col = Ui.column(ctx);
        Ui.pad(col, 12);

        col.addView(Ui.button(ctx, "+ New environment", true, v -> edit(new Environment(""))), Ui.fill());
        TextView hint = Ui.text(ctx,
                "Use {{variable}} in URL, params, headers, auth, or body. Tap an environment to activate it.",
                12, Ui.MUTED);
        hint.setPadding(0, Ui.dp(ctx, 8), 0, 0);
        col.addView(hint);

        list = Ui.column(ctx);
        col.addView(list);
        root.addView(col);
    }

    @Override public View view() { return root; }

    @Override public void onShow() {
        list.removeAllViews();
        String active = app.environments.activeId();
        List<Environment> all = app.environments.all();
        if (all.isEmpty()) {
            LinearLayout card = Ui.card(ctx);
            card.addView(Ui.bold(ctx, "No environments yet", 15, Ui.TEXT));
            TextView sub = Ui.text(ctx,
                    "Create one (e.g. Local or Production) to store base URLs and tokens.",
                    13, Ui.MUTED);
            sub.setPadding(0, Ui.dp(ctx, 4), 0, 0);
            card.addView(sub);
            list.addView(card, Ui.fillWithTop(ctx, 12));
            return;
        }
        LinearLayout card = Ui.card(ctx);
        card.setPadding(0, 0, 0, 0);
        for (int i = 0; i < all.size(); i++) {
            Environment e = all.get(i);
            if (i > 0) card.addView(Ui.divider(ctx));
            boolean isActive = e.id.equals(active);
            LinearLayout row = Ui.row(ctx);
            row.setBackground(Ui.ripple(ctx, isActive ? Ui.ACCENT_SOFT : Ui.CARD, 0, 0, 0x14D84E1B));
            Ui.pad(row, 12, 12);
            row.setOnClickListener(v -> {
                app.environments.setActive(isActive ? null : e.id);
                onEnvChanged.run();
                onShow();
            });
            TextView badge = Ui.badge(ctx, isActive ? "ACTIVE" : "OFF",
                    isActive ? Ui.ACCENT : Ui.MUTED, isActive ? Ui.CARD : Ui.SURFACE);
            LinearLayout.LayoutParams blp = Ui.wrap();
            blp.rightMargin = Ui.dp(ctx, 10);
            row.addView(badge, blp);

            LinearLayout info = Ui.column(ctx);
            info.addView(Ui.bold(ctx, e.name, 14, Ui.TEXT));
            info.addView(Ui.text(ctx, e.vars.size() + " variable(s)", 11, Ui.MUTED));
            row.addView(info, Ui.weight(1));
            row.addView(action("Edit", Ui.INFO, v -> edit(e)));
            row.addView(action("Delete", Ui.ERR, v -> Dialogs.confirm(ctx, "Delete \"" + e.name + "\"?", () -> {
                app.environments.delete(e.id);
                onEnvChanged.run();
                onShow();
            })));
            card.addView(row);
        }
        list.addView(card, Ui.fillWithTop(ctx, 10));
    }

    private TextView action(String label, int color, View.OnClickListener l) {
        TextView t = Ui.bold(ctx, label, 12, color);
        Ui.pad(t, 8, 4);
        t.setOnClickListener(l);
        return t;
    }

    private void edit(Environment env) {
        LinearLayout box = Ui.column(ctx);
        Ui.pad(box, 12);
        EditText name = Ui.input(ctx, "Environment name (e.g. Local)");
        name.setText(env.name);
        KeyValueEditor vars = new KeyValueEditor(ctx);
        vars.setItems(env.vars);
        box.addView(name, Ui.fill());
        box.addView(vars, Ui.fillWithTop(ctx, 10));
        Dialogs.custom(ctx, "Environment", box, () -> {
            String n = name.getText().toString().trim();
            if (n.isEmpty()) return;
            env.name = n;
            env.vars = vars.getItems();
            app.environments.save(env);
            onEnvChanged.run();
            onShow();
        });
    }
}
