package com.icl.droidpostman.data;

import android.content.Context;
import android.content.SharedPreferences;
import com.icl.droidpostman.domain.gateway.CookieJar;
import com.icl.droidpostman.domain.gateway.SecretCipher;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Optional persistent CookieJar backed by an encrypted cookies.json file. */
public final class PersistentCookieJar implements CookieJar {
    private static final String KEY_PERSIST = "persist_cookies";

    private final InMemoryCookieJar inner = new InMemoryCookieJar();
    private final SharedPreferences prefs;
    private final File file;
    private final SecretCipher cipher;
    private boolean persistent;

    public PersistentCookieJar(Context context, File dir, SecretCipher cipher) {
        this.prefs = context.getSharedPreferences("droidpostman", Context.MODE_PRIVATE);
        this.file = new File(dir, "cookies.json");
        this.cipher = cipher;
        this.persistent = prefs.getBoolean(KEY_PERSIST, false);
        if (this.persistent) loadFromDisk();
    }

    @Override public synchronized String headerFor(String url) {
        return inner.headerFor(url);
    }

    @Override public synchronized void saveFrom(String url, List<String> setCookieHeaders) {
        inner.saveFrom(url, setCookieHeaders);
        if (persistent) saveToDisk();
    }

    @Override public synchronized int count() {
        return inner.count();
    }

    @Override public synchronized List<String> summary() {
        return inner.summary();
    }

    @Override public synchronized void clear() {
        inner.clear();
        deleteFile();
    }

    @Override public synchronized boolean isPersistent() {
        return persistent;
    }

    @Override public synchronized void setPersistent(boolean enabled) {
        this.persistent = enabled;
        prefs.edit().putBoolean(KEY_PERSIST, enabled).apply();
        if (enabled) saveToDisk();
        else deleteFile();
    }

    private void loadFromDisk() {
        if (!file.exists()) return;
        try {
            String raw = readText();
            JSONArray arr = new JSONArray(raw);
            List<InMemoryCookieJar.Entry> list = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String value = cipher != null ? cipher.decrypt(o.optString("v")) : o.optString("v");
                list.add(new InMemoryCookieJar.Entry(
                        o.optString("n"),
                        value,
                        o.optString("d"),
                        o.optBoolean("ho", true),
                        o.optString("p", "/"),
                        o.optBoolean("s", false),
                        o.optLong("e", 0)));
            }
            inner.restore(list);
        } catch (IOException | JSONException ignored) {
            // ignore corrupt/unreadable cookie store rather than crash
        }
    }

    private void saveToDisk() {
        try {
            List<InMemoryCookieJar.Entry> entries = inner.snapshot();
            if (entries.isEmpty()) {
                deleteFile();
                return;
            }
            JSONArray arr = new JSONArray();
            for (InMemoryCookieJar.Entry e : entries) {
                String value = cipher != null ? cipher.encrypt(e.value) : e.value;
                arr.put(new JSONObject()
                        .put("n", e.name)
                        .put("v", value)
                        .put("d", e.domain)
                        .put("ho", e.hostOnly)
                        .put("p", e.path)
                        .put("s", e.secure)
                        .put("e", e.expiresAtMs));
            }
            File tmp = new File(file.getPath() + ".tmp");
            try (OutputStream os = new FileOutputStream(tmp)) {
                os.write(arr.toString().getBytes(StandardCharsets.UTF_8));
            }
            if (!tmp.renameTo(file)) tmp.delete();
        } catch (IOException | JSONException ignored) {
            // best-effort persistence
        }
    }

    private void deleteFile() {
        if (file.exists()) file.delete();
    }

    private String readText() throws IOException {
        try (InputStream is = new FileInputStream(file)) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toString("UTF-8");
        }
    }
}
