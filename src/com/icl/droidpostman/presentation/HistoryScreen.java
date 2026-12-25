package com.icl.droidpostman.presentation;

import android.content.Context;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.icl.droidpostman.di.AppContainer;
import com.icl.droidpostman.domain.model.ApiRequest;
import com.icl.droidpostman.presentation.ui.Dialogs;
import com.icl.droidpostman.presentation.ui.Ui;
import java.util.List;
import java.util.function.Consumer;

final class HistoryScreen implements Screen {
    private final Context ctx;
    private final AppContainer app;
    private final Consumer<ApiRequest> opener;
    private final ScrollView root;
    private final TextView countLabel;
    private final LinearLayout list;

    HistoryScreen(Context ctx, AppContainer app, Consumer<ApiRequest> opener) {
        this.ctx = ctx;
        this.app = app;
        this.opener = opener;
        root = new ScrollView(ctx);
        root.setBackgroundColor(Ui.BG);
        LinearLayout col = Ui.column(ctx);
        Ui.pad(col, 12);

        LinearLayout header = Ui.row(ctx);
        countLabel = Ui.bold(ctx, "History", 14, Ui.TEXT);
        header.addView(countLabel, Ui.weight(1));
        header.addView(Ui.button(ctx, "Clear all", false, v ->
                Dialogs.confirm(ctx, "Clear all history?", () -> {
                    app.history.clear();
                    onShow();
                })), Ui.wrap());
        col.addView(header, Ui.fill());

        list = Ui.column(ctx);
        col.addView(list);
        root.addView(col);
    }

    @Override public View view() { return root; }

    @Override public void onShow() {
        list.removeAllViews();
        List<ApiRequest> all = app.history.all();
        countLabel.setText("Recent requests (" + all.size() + "/100)");
        if (all.isEmpty()) {
            LinearLayout empty = Ui.card(ctx);
            empty.addView(Ui.bold(ctx, "History is empty", 15, Ui.TEXT));
            TextView sub = Ui.text(ctx, "Requests you send are recorded here automatically.", 13, Ui.MUTED);
            sub.setPadding(0, Ui.dp(ctx, 4), 0, 0);
            empty.addView(sub);
            list.addView(empty, Ui.fillWithTop(ctx, 12));
            return;
        }
        LinearLayout card = Ui.card(ctx);
        card.setPadding(0, 0, 0, 0);
        for (int i = 0; i < all.size(); i++) {
            ApiRequest r = all.get(i);
            if (i > 0) card.addView(Ui.divider(ctx));
            String when = DateFormat.format("dd MMM HH:mm", r.createdAt).toString();
            card.addView(Ui.requestRow(ctx, r.method, r.url, when,
                    v -> opener.accept(r.copy()),
                    v -> {
                        app.history.delete(r.id);
                        onShow();
                    }));
        }
        list.addView(card, Ui.fillWithTop(ctx, 10));
    }
}
