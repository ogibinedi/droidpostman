package com.icl.droidpostman.presentation;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.icl.droidpostman.di.AppContainer;
import com.icl.droidpostman.domain.model.Environment;
import com.icl.droidpostman.domain.usecase.PassphraseCrypto;
import com.icl.droidpostman.presentation.ui.Dialogs;
import com.icl.droidpostman.presentation.ui.KeyValueEditor;
import com.icl.droidpostman.presentation.ui.Ui;
import java.io.IOException;
import java.util.List;

final class EnvironmentScreen implements Screen {
    private final Context ctx;
    private final AppContainer app;
    private final FilePickerHost picker;
    private final Runnable onEnvChanged;
    private final ScrollView root;
    private final LinearLayout list;

    EnvironmentScreen(Context ctx, AppContainer app, FilePickerHost picker, Runnable onEnvChanged) {
        this.ctx = ctx;
        this.app = app;
        this.picker = picker;
        this.onEnvChanged = onEnvChanged;
        root = new ScrollView(ctx);
        root.setBackgroundColor(Ui.BG);
        LinearLayout col = Ui.column(ctx);
        Ui.pad(col, 12);

        LinearLayout bar = Ui.row(ctx);
        bar.addView(Ui.button(ctx, "+ New environment", true, v -> edit(new Environment(""))),
                Ui.weight(ctx, 1, 0, 0, 4, 0));
        bar.addView(Ui.button(ctx, "Import JSON", false, v -> importMenu()),
                Ui.weight(ctx, 1, 4, 0, 0, 0));
        col.addView(bar, Ui.fill());

        TextView hint = Ui.text(ctx,
                "Use {{variable}} in URL, params, headers, auth, or body. Mark tokens as Key to mask them and strip them on export.",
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
            row.addView(action("Export", Ui.INFO, v -> exportMenu(e)));
            row.addView(action("Edit", Ui.MUTED, v -> edit(e)));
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
        Ui.pad(t, 7, 4);
        t.setOnClickListener(l);
        return t;
    }

    private void edit(Environment env) {
        LinearLayout box = Ui.column(ctx);
        Ui.pad(box, 12);
        EditText name = Ui.input(ctx, "Environment name (e.g. Local)");
        name.setText(env.name);
        KeyValueEditor vars = new KeyValueEditor(ctx);
        vars.setSecretsEnabled(true);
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

    private void importMenu() {
        Dialogs.choices(ctx, "Import environment JSON",
                new String[]{"Pick JSON file", "Paste JSON text"}, which -> {
                    if (which == 0) {
                        picker.openJsonFile(this::doImport);
                    } else {
                        Dialogs.multiline(ctx, "Paste Environment JSON",
                                "{\"name\":\"Local\",\"values\":[...]}", "Import", this::doImport);
                    }
                });
    }

    private void doImport(String text) {
        if (PassphraseCrypto.isEncrypted(text)) {
            promptPassphrase("Decrypt environment", "Enter passphrase", pass -> {
                try {
                    String plain = PassphraseCrypto.decrypt(text, pass);
                    importDecoded(plain);
                } catch (IOException e) {
                    Toast.makeText(ctx, e.getMessage(), Toast.LENGTH_LONG).show();
                }
            });
            return;
        }
        importDecoded(text);
    }

    private void importDecoded(String text) {
        try {
            Environment env = app.envCodec.decode(text);
            app.environments.save(env);
            Toast.makeText(ctx, "Imported \"" + env.name + "\" (" + env.vars.size() + " vars)",
                    Toast.LENGTH_SHORT).show();
            onEnvChanged.run();
            onShow();
        } catch (IOException e) {
            Toast.makeText(ctx, "Import failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void promptPassphrase(String title, String hint, Dialogs.OnText onOk) {
        EditText input = Ui.input(ctx, hint);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        LinearLayout box = Ui.column(ctx);
        Ui.pad(box, 16);
        box.addView(input, Ui.fill());
        Dialogs.custom(ctx, title, box, () -> {
            String pass = input.getText().toString();
            if (pass.isEmpty()) {
                Toast.makeText(ctx, "Passphrase required", Toast.LENGTH_SHORT).show();
                return;
            }
            onOk.accept(pass);
        });
    }

    private void exportMenu(Environment env) {
        Dialogs.choices(ctx, "Export \"" + env.name + "\"",
                new String[]{
                        "Save JSON (exclude secrets)",
                        "Save JSON (include secrets)",
                        "Save encrypted (passphrase)",
                        "Copy JSON (exclude secrets)",
                        "Copy JSON (include secrets)",
                        "Copy encrypted (passphrase)"
                }, which -> {
                    String safeName = env.name.replaceAll("[^a-zA-Z0-9._-]+", "_");
                    if (which == 2 || which == 5) {
                        promptPassphrase("Encrypt environment", "Passphrase (min 4 chars recommended)", pass -> {
                            try {
                                String encrypted = PassphraseCrypto.encrypt(app.envCodec.encode(env, true), pass);
                                if (which == 2) {
                                    picker.saveFile(safeName + ".dpenc.txt", encrypted, "text/plain");
                                } else {
                                    ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                                    cm.setPrimaryClip(ClipData.newPlainText(env.name, encrypted));
                                    Toast.makeText(ctx, "Encrypted environment copied", Toast.LENGTH_SHORT).show();
                                }
                            } catch (IOException e) {
                                Toast.makeText(ctx, "Encrypt failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                            }
                        });
                        return;
                    }
                    boolean includeSecrets = which == 1 || which == 4;
                    String json = app.envCodec.encode(env, includeSecrets);
                    if (which < 2) {
                        picker.saveFile(safeName + ".postman_environment.json", json, "application/json");
                    } else {
                        ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                        cm.setPrimaryClip(ClipData.newPlainText(env.name, json));
                        Toast.makeText(ctx, "Environment JSON copied", Toast.LENGTH_SHORT).show();
                    }
                });
    }
}
