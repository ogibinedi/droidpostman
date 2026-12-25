package com.icl.droidpostman.data;

import com.icl.droidpostman.domain.gateway.SecretCipher;
import com.icl.droidpostman.domain.model.RequestCollection;
import com.icl.droidpostman.domain.repository.CollectionRepository;
import java.io.File;
import org.json.JSONException;
import org.json.JSONObject;

public final class FileCollectionRepository extends FileRepository<RequestCollection> implements CollectionRepository {
    private final SecretCipher cipher;

    public FileCollectionRepository(File dir, SecretCipher cipher) {
        super(new File(dir, "collections.json"));
        this.cipher = cipher;
    }

    @Override String idOf(RequestCollection c) { return c.id; }

    @Override JSONObject toJson(RequestCollection c) throws JSONException { return JsonMapper.collection(c, cipher); }

    @Override RequestCollection fromJson(JSONObject o) { return JsonMapper.collection(o, cipher); }
}
