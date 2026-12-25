package com.icl.droidpostman.data;

import android.content.Context;
import android.content.SharedPreferences;
import com.icl.droidpostman.domain.gateway.SecretCipher;
import com.icl.droidpostman.domain.model.Environment;
import com.icl.droidpostman.domain.repository.EnvironmentRepository;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONException;
import org.json.JSONObject;

public final class FileEnvironmentRepository extends FileRepository<Environment> implements EnvironmentRepository {
    private static final String KEY_ACTIVE = "active_env";
    private final SharedPreferences prefs;
    private final SecretCipher cipher;
    private List<Environment> cache;

    public FileEnvironmentRepository(Context context, File dir, SecretCipher cipher) {
        super(new File(dir, "environments.json"));
        this.cipher = cipher;
        prefs = context.getSharedPreferences("droidpostman", Context.MODE_PRIVATE);
    }

    @Override public synchronized List<Environment> all() {
        if (cache == null) cache = super.all();
        return new ArrayList<>(cache);
    }

    @Override public synchronized void save(Environment item) {
        super.save(item);
        cache = null;
    }

    @Override public synchronized Environment active() {
        String id = activeId();
        if (id == null) return null;
        for (Environment e : all()) if (e.id.equals(id)) return e;
        return null;
    }

    @Override public String activeId() {
        return prefs.getString(KEY_ACTIVE, null);
    }

    @Override public void setActive(String idOrNull) {
        prefs.edit().putString(KEY_ACTIVE, idOrNull).apply();
    }

    @Override public synchronized void delete(String id) {
        super.delete(id);
        cache = null;
        if (id.equals(activeId())) setActive(null);
    }

    @Override String idOf(Environment e) { return e.id; }

    @Override JSONObject toJson(Environment e) throws JSONException { return JsonMapper.environment(e, cipher); }

    @Override Environment fromJson(JSONObject o) { return JsonMapper.environment(o, cipher); }
}
