package com.icl.droidpostman.presentation.ui;

import android.content.Context;
import android.text.InputType;
import android.text.method.PasswordTransformationMethod;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.icl.droidpostman.domain.model.KeyValue;
import java.util.ArrayList;
import java.util.List;

/** Editable list of enabled/key/value rows for params, headers, env vars, form and multipart bodies. */
public final class KeyValueEditor extends LinearLayout {
    public interface FileChooser {
        void pick(FilePicked callback);
    }

    public interface FilePicked {
        void onPicked(String uri, String displayName);
    }

    private static final class Holder {
        CheckBox on;
        EditText key, value;
        Button fileBtn, secretBtn;
        String fileUri;
        boolean secret;
    }

    private final LinearLayout rows;
    private FileChooser fileChooser;
    private boolean secretsEnabled;

    public KeyValueEditor(Context c) {
        super(c);
        setOrientation(VERTICAL);
        rows = Ui.column(c);
        addView(rows);
        LinearLayout.LayoutParams btnLp = Ui.wrap();
        btnLp.topMargin = Ui.dp(c, 6);
        addView(Ui.subtleButton(c, "+ Add row", v -> addRow(new KeyValue("", "", true))), btnLp);
    }

    public void setFileChooser(FileChooser chooser) {
        this.fileChooser = chooser;
    }

    public void setSecretsEnabled(boolean enabled) {
        this.secretsEnabled = enabled;
    }

    public void setItems(List<KeyValue> items) {
        rows.removeAllViews();
        for (KeyValue kv : items) addRow(kv);
        if (items.isEmpty()) addRow(new KeyValue("", "", true));
    }

    public List<KeyValue> getItems() {
        List<KeyValue> out = new ArrayList<>();
        for (int i = 0; i < rows.getChildCount(); i++) {
            Holder h = (Holder) rows.getChildAt(i).getTag();
            String k = h.key.getText().toString();
            String v = h.value.getText().toString();
            if (k.isEmpty() && v.isEmpty() && h.fileUri == null) continue;
            out.add(new KeyValue(k, v, h.on.isChecked(), h.fileUri, h.secret));
        }
        return out;
    }

    private void addRow(KeyValue kv) {
        Context c = getContext();
        final LinearLayout row = Ui.row(c);
        LinearLayout.LayoutParams rlp = Ui.fill();
        rlp.bottomMargin = Ui.dp(c, 6);
        Holder h = new Holder();
        h.fileUri = kv.file;
        h.secret = kv.secret;
        h.on = new CheckBox(c);
        h.on.setChecked(kv.enabled);
        h.key = Ui.input(c, "Key");
        h.key.setText(kv.key);
        h.value = Ui.input(c, "Value");
        h.value.setText(kv.value);
        row.addView(h.on, Ui.wrap());
        row.addView(h.key, Ui.weight(c, 1, 0, 0, 4, 0));
        row.addView(h.value, Ui.weight(c, 1, 0, 0, 4, 0));

        if (secretsEnabled) {
            applyMask(h);
            h.secretBtn = Ui.subtleButton(c, h.secret ? "Key" : "Txt", v -> {
                h.secret = !h.secret;
                applyMask(h);
                h.secretBtn.setText(h.secret ? "Key" : "Txt");
            });
            LinearLayout.LayoutParams slp = Ui.wrap();
            slp.rightMargin = Ui.dp(c, 2);
            row.addView(h.secretBtn, slp);
        }

        if (fileChooser != null) {
            h.fileBtn = Ui.subtleButton(c, kv.isFile() ? "× File" : "File", v -> {
                if (h.fileUri != null) {
                    h.fileUri = null;
                    h.value.setEnabled(true);
                    h.value.setText("");
                    h.fileBtn.setText("File");
                } else {
                    fileChooser.pick((uri, name) -> {
                        h.fileUri = uri;
                        h.value.setText(name);
                        h.value.setEnabled(false);
                        h.fileBtn.setText("× File");
                    });
                }
            });
            if (kv.isFile()) h.value.setEnabled(false);
            LinearLayout.LayoutParams flp = Ui.wrap();
            flp.rightMargin = Ui.dp(c, 2);
            row.addView(h.fileBtn, flp);
        }

        TextView x = Ui.bold(c, "✕", 14, Ui.MUTED);
        Ui.pad(x, 8, 6);
        x.setOnClickListener(v -> rows.removeView(row));
        row.addView(x);
        row.setTag(h);
        rows.addView(row, rlp);
    }

    private static void applyMask(Holder h) {
        int pos = h.value.getSelectionEnd();
        if (h.secret) {
            h.value.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            h.value.setTransformationMethod(PasswordTransformationMethod.getInstance());
        } else {
            h.value.setInputType(InputType.TYPE_CLASS_TEXT);
            h.value.setTransformationMethod(null);
        }
        if (pos >= 0 && pos <= h.value.getText().length()) h.value.setSelection(pos);
    }
}
