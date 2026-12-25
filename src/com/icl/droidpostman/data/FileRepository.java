package com.icl.droidpostman.data;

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

/** Generic JSON-array-in-a-file store. Subclasses only describe how to map one item. */
abstract class FileRepository<T> {
    private final File file;
    private volatile boolean loadFailed;

    FileRepository(File file) {
        this.file = file;
    }

    abstract String idOf(T item);

    abstract JSONObject toJson(T item) throws JSONException;

    abstract T fromJson(JSONObject json);

    public synchronized List<T> all() {
        List<T> out = new ArrayList<>();
        loadFailed = false;
        if (!file.exists()) return out;
        try {
            JSONArray arr = new JSONArray(readText());
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) out.add(fromJson(o));
            }
        } catch (JSONException e) {
            backupCorruptFile();
        } catch (IOException e) {
            loadFailed = true;
        }
        return out;
    }

    private void backupCorruptFile() {
        File backup = new File(file.getPath() + ".corrupt-" + System.currentTimeMillis() + ".bak");
        if (!file.renameTo(backup)) {
            loadFailed = true;
        }
    }

    synchronized void writeAll(List<T> items) {
        if (loadFailed) {
            throw new IllegalStateException("Refusing to overwrite unreadable " + file.getName());
        }
        try {
            JSONArray arr = new JSONArray();
            for (T t : items) arr.put(toJson(t));
            File tmp = new File(file.getPath() + ".tmp");
            try (OutputStream os = new FileOutputStream(tmp)) {
                os.write(arr.toString().getBytes(StandardCharsets.UTF_8));
            }
            if (!tmp.renameTo(file)) throw new IOException("rename failed");
        } catch (IOException | JSONException e) {
            throw new IllegalStateException("Cannot save " + file.getName(), e);
        }
    }

    public synchronized void save(T item) {
        List<T> items = all();
        boolean replaced = false;
        for (int i = 0; i < items.size(); i++) {
            if (idOf(items.get(i)).equals(idOf(item))) {
                items.set(i, item);
                replaced = true;
                break;
            }
        }
        if (!replaced) items.add(item);
        writeAll(items);
    }

    public synchronized void delete(String id) {
        List<T> items = all();
        for (int i = items.size() - 1; i >= 0; i--) if (idOf(items.get(i)).equals(id)) items.remove(i);
        writeAll(items);
    }

    private String readText() throws IOException {
        try (InputStream is = new FileInputStream(file)) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toString("UTF-8");
        }
    }
}
