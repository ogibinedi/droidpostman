package com.icl.droidpostman.data;

import com.icl.droidpostman.domain.gateway.SecretCipher;
import com.icl.droidpostman.domain.model.ApiRequest;
import com.icl.droidpostman.domain.repository.HistoryRepository;
import java.io.File;
import java.util.List;
import java.util.UUID;
import org.json.JSONException;
import org.json.JSONObject;

public final class FileHistoryRepository extends FileRepository<ApiRequest> implements HistoryRepository {
    private static final int MAX = 100;
    private final SecretCipher cipher;

    public FileHistoryRepository(File dir, SecretCipher cipher) {
        super(new File(dir, "history.json"));
        this.cipher = cipher;
    }

    @Override public synchronized void add(ApiRequest request) {
        ApiRequest entry = request.copy();
        entry.id = UUID.randomUUID().toString();
        entry.createdAt = System.currentTimeMillis();
        List<ApiRequest> items = all();
        items.add(0, entry);
        while (items.size() > MAX) items.remove(items.size() - 1);
        writeAll(items);
    }

    @Override public synchronized void clear() {
        writeAll(new java.util.ArrayList<ApiRequest>());
    }

    @Override String idOf(ApiRequest r) { return r.id; }

    @Override JSONObject toJson(ApiRequest r) throws JSONException { return JsonMapper.request(r, cipher); }

    @Override ApiRequest fromJson(JSONObject o) { return JsonMapper.request(o, cipher); }
}
