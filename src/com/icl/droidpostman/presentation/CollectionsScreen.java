package com.icl.droidpostman.presentation;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.icl.droidpostman.di.AppContainer;
import com.icl.droidpostman.domain.gateway.HttpGateway;
import com.icl.droidpostman.domain.model.ApiRequest;
import com.icl.droidpostman.domain.model.Environment;
import com.icl.droidpostman.domain.model.RequestCollection;
import com.icl.droidpostman.domain.usecase.AssertionEvaluator;
import com.icl.droidpostman.domain.usecase.CollectionRunner;
import com.icl.droidpostman.presentation.ui.Dialogs;
import com.icl.droidpostman.presentation.ui.Ui;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;

final class CollectionsScreen implements Screen {
    private final Context ctx;
    private final AppContainer app;
    private final FilePickerHost picker;
    private final Consumer<ApiRequest> opener;
    private final ScrollView root;
    private final EditText searchInput;
    private final LinearLayout list;
    private final Runnable onEnvChanged;
    private String query = "";

    CollectionsScreen(Context ctx, AppContainer app, FilePickerHost picker, Consumer<ApiRequest> opener,
                      Runnable onEnvChanged) {
        this.ctx = ctx;
        this.app = app;
        this.picker = picker;
        this.opener = opener;
        this.onEnvChanged = onEnvChanged;
        root = new ScrollView(ctx);
        root.setBackgroundColor(Ui.BG);
        LinearLayout col = Ui.column(ctx);
        Ui.pad(col, 12);

        LinearLayout bar = Ui.row(ctx);
        bar.addView(Ui.button(ctx, "+ New collection", true, v ->
                Dialogs.prompt(ctx, "New collection", "Name", "", name -> {
                    app.collections.save(new RequestCollection(name));
                    onShow();
                })), Ui.weight(ctx, 1, 0, 0, 4, 0));
        bar.addView(Ui.button(ctx, "Import JSON", false, v -> importMenu()),
                Ui.weight(ctx, 1, 4, 0, 0, 0));
        col.addView(bar, Ui.fill());

        searchInput = Ui.input(ctx, "Search collections or requests…");
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                query = s.toString().trim().toLowerCase(Locale.US);
                onShow();
            }
        });
        col.addView(searchInput, Ui.fillWithTop(ctx, 8));

        list = Ui.column(ctx);
        col.addView(list);
        root.addView(col);
    }

    @Override public View view() { return root; }

    @Override public void onShow() {
        list.removeAllViews();
        List<RequestCollection> all = app.collections.all();
        if (all.isEmpty()) {
            addEmpty("No collections yet",
                    "Save a request from the Request tab, or import a Postman v2.1 JSON collection.");
            return;
        }
        int shown = 0;
        for (RequestCollection c : all) {
            if (addCollection(c)) shown++;
        }
        if (shown == 0) {
            addEmpty("No matching requests", "Try another search keyword.");
        }
    }

    private void addEmpty(String title, String body) {
        LinearLayout card = Ui.card(ctx);
        card.addView(Ui.bold(ctx, title, 15, Ui.TEXT));
        TextView sub = Ui.text(ctx, body, 13, Ui.MUTED);
        sub.setPadding(0, Ui.dp(ctx, 4), 0, 0);
        card.addView(sub);
        list.addView(card, Ui.fillWithTop(ctx, 12));
    }

    private boolean addCollection(RequestCollection c) {
        boolean colMatch = query.isEmpty() || c.name.toLowerCase(Locale.US).contains(query);
        int matches = 0;
        for (ApiRequest r : c.requests) {
            if (colMatch || matchesRequest(r)) matches++;
        }
        if (!colMatch && matches == 0) return false;

        LinearLayout card = Ui.card(ctx);
        card.setPadding(0, 0, 0, 0);

        LinearLayout header = Ui.row(ctx);
        Ui.pad(header, 12, 10);
        header.setBackground(Ui.rounded(ctx, Ui.SURFACE, 0, 10));
        TextView name = Ui.bold(ctx, c.name, 15, Ui.TEXT);
        header.addView(name, Ui.weight(1));
        TextView count = Ui.badge(ctx, String.valueOf(c.requests.size()), Ui.ACCENT, Ui.ACCENT_SOFT);
        header.addView(count, Ui.wrap());
        if (!c.requests.isEmpty()) header.addView(action("Run", Ui.OK, v -> runCollection(c)));
        header.addView(action("Export", Ui.INFO, v -> exportMenu(c)));
        header.addView(action("Rename", Ui.MUTED, v ->
                Dialogs.prompt(ctx, "Rename collection", "Name", c.name, n -> {
                    c.name = n;
                    app.collections.save(c);
                    onShow();
                })));
        header.addView(action("Delete", Ui.ERR, v ->
                Dialogs.confirm(ctx, "Delete collection \"" + c.name + "\"?", () -> {
                    app.collections.delete(c.id);
                    onShow();
                })));
        card.addView(header, Ui.fill());

        if (c.requests.isEmpty()) {
            TextView empty = Ui.text(ctx, "Empty collection", 12, Ui.MUTED);
            Ui.pad(empty, 12, 10);
            card.addView(empty);
        }
        String lastFolder = null;
        for (ApiRequest r : c.requests) {
            if (!colMatch && !matchesRequest(r)) continue;
            String folder = r.folder == null ? "" : r.folder.trim();
            if (!folder.isEmpty() && !folder.equals(lastFolder)) {
                card.addView(Ui.divider(ctx));
                TextView fh = Ui.bold(ctx, "▸ " + folder, 11, Ui.MUTED);
                fh.setBackgroundColor(Ui.SURFACE);
                Ui.pad(fh, 12, 6);
                card.addView(fh, Ui.fill());
            }
            lastFolder = folder;
            card.addView(Ui.divider(ctx));
            String title = r.displayName();
            String subtitle = title.equals(r.url) ? null : r.url;
            card.addView(Ui.requestRow(ctx, r.method, title, subtitle,
                    v -> opener.accept(r.copy()),
                    v -> {
                        ApiRequest dup = r.copy();
                        dup.id = UUID.randomUUID().toString();
                        dup.name = r.displayName() + " (copy)";
                        dup.createdAt = System.currentTimeMillis();
                        c.requests.add(dup);
                        app.collections.save(c);
                        Toast.makeText(ctx, "Duplicated", Toast.LENGTH_SHORT).show();
                        onShow();
                    },
                    v -> Dialogs.confirm(ctx, "Delete request?", () -> {
                        c.requests.remove(r);
                        app.collections.save(c);
                        onShow();
                    })));
        }
        list.addView(card, Ui.fillWithTop(ctx, 10));
        return true;
    }

    private boolean matchesRequest(ApiRequest r) {
        return r.displayName().toLowerCase(Locale.US).contains(query)
                || (r.folder != null && r.folder.toLowerCase(Locale.US).contains(query))
                || r.url.toLowerCase(Locale.US).contains(query)
                || r.method.toLowerCase(Locale.US).contains(query);
    }

    private TextView action(String label, int color, View.OnClickListener l) {
        TextView t = Ui.bold(ctx, label, 12, color);
        Ui.pad(t, 7, 4);
        t.setOnClickListener(l);
        return t;
    }

    private void importMenu() {
        Dialogs.choices(ctx, "Import Postman v2.1",
                new String[]{"Pick JSON file", "Paste JSON text"}, which -> {
                    if (which == 0) {
                        picker.openJsonFile(this::doImport);
                    } else {
                        Dialogs.multiline(ctx, "Paste Postman v2.1 JSON",
                                "{\"info\":{\"name\":\"...\"},\"item\":[...]}", "Import", this::doImport);
                    }
                });
    }

    private void doImport(String text) {
        try {
            RequestCollection c = app.importCollection.execute(text);
            String msg = "Imported \"" + c.name + "\" (" + c.requests.size() + " requests)";
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show();
            if (!c.variables.isEmpty()) {
                Dialogs.confirm(ctx,
                        "This collection defines " + c.variables.size()
                                + " variable(s). Import them as an Environment so {{var}} works?",
                        () -> {
                            Environment env = new Environment(c.name + " (vars)");
                            env.vars = ApiRequest.copyList(c.variables);
                            app.environments.save(env);
                            app.environments.setActive(env.id);
                            onEnvChanged.run();
                            Toast.makeText(ctx, "Active environment: \"" + env.name + "\"",
                                    Toast.LENGTH_SHORT).show();
                        });
            }
            onShow();
        } catch (IOException e) {
            Toast.makeText(ctx, "Import failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void runCollection(RequestCollection c) {
        Handler main = new Handler(Looper.getMainLooper());
        LinearLayout box = Ui.column(ctx);
        Ui.pad(box, 14);
        TextView summary = Ui.bold(ctx, "Running 0/" + c.requests.size() + "…", 13, Ui.INFO);
        box.addView(summary, Ui.fill());
        LinearLayout rows = Ui.column(ctx);
        box.addView(rows, Ui.fillWithTop(ctx, 8));
        ScrollView sv = new ScrollView(ctx);
        sv.addView(box);

        HttpGateway.Cancellation cancel = new HttpGateway.Cancellation();
        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(ctx)
                .setTitle("Run: " + c.name)
                .setView(sv)
                .setPositiveButton("Close", (d, w) -> cancel.cancel())
                .setOnCancelListener(d -> cancel.cancel())
                .show();

        int[] stats = new int[3]; // passed, failed, totalMs
        app.io.submit(() -> {
            Environment env = app.environments.active();
            app.collectionRunner.run(c, env, cancel, (idx, total, step) -> main.post(() -> {
                if (!dialog.isShowing()) return;
                if (step.passed) stats[0]++; else stats[1]++;
                stats[2] += (int) step.timeMs;
                summary.setText((idx + 1) + "/" + total + " done  ·  "
                        + stats[0] + " pass, " + stats[1] + " fail  ·  " + stats[2] + " ms");
                summary.setTextColor(stats[1] > 0 ? Ui.ERR : Ui.OK);

                LinearLayout row = Ui.column(ctx);
                row.setBackground(Ui.rounded(ctx, step.passed ? Ui.OK_SOFT : Ui.ERR_SOFT, Ui.LINE, 6));
                Ui.pad(row, 8, 6);
                String statusStr = step.error != null ? "ERR" : String.valueOf(step.code);
                row.addView(Ui.bold(ctx,
                        (step.passed ? "PASS  " : "FAIL  ") + step.method + " " + step.name
                                + "  (" + statusStr + ", " + step.timeMs + " ms)",
                        12, step.passed ? Ui.OK : Ui.ERR));
                if (step.error != null) {
                    row.addView(Ui.text(ctx, step.error, 11, Ui.ERR));
                } else {
                    for (AssertionEvaluator.Result a : step.assertions) {
                        if (!a.passed) {
                            row.addView(Ui.text(ctx, "✗ " + a.rule + " → " + a.detail, 11, Ui.ERR));
                        }
                    }
                }
                rows.addView(row, Ui.fillWithTop(ctx, 6));
            }));
            main.post(() -> {
                if (!dialog.isShowing()) return;
                if (cancel.isCancelled()) {
                    summary.setText("Stopped  ·  " + stats[0] + " pass, " + stats[1] + " fail");
                    summary.setTextColor(Ui.WARN);
                }
            });
        });
    }

    private void exportMenu(RequestCollection c) {
        String filename = c.name.replaceAll("[^a-zA-Z0-9._-]+", "_") + ".postman_collection.json";
        Dialogs.choices(ctx, "Export \"" + c.name + "\"",
                new String[]{
                        "Save JSON (exclude secrets)",
                        "Save JSON (include secrets)",
                        "Copy JSON (exclude secrets)",
                        "Copy JSON (include secrets)"
                }, which -> {
                    boolean includeSecrets = which == 1 || which == 3;
                    String json = app.codec.encode(c, includeSecrets);
                    if (which < 2) {
                        picker.saveFile(filename, json, "application/json");
                    } else {
                        ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                        cm.setPrimaryClip(ClipData.newPlainText(c.name, json));
                        Toast.makeText(ctx, "Collection JSON copied", Toast.LENGTH_SHORT).show();
                    }
                });
    }
}
