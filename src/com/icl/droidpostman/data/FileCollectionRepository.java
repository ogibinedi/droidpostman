package com.icl.droidpostman.data;

import com.icl.droidpostman.domain.model.RequestCollection;
import com.icl.droidpostman.domain.repository.CollectionRepository;
import java.io.File;
import org.json.JSONException;
import org.json.JSONObject;

public final class FileCollectionRepository extends FileRepository<RequestCollection> implements CollectionRepository {
    public FileCollectionRepository(File dir) {
        super(new File(dir, "collections.json"));
    }

    @Override String idOf(RequestCollection c) { return c.id; }

    @Override JSONObject toJson(RequestCollection c) throws JSONException { return JsonMapper.collection(c); }

    @Override RequestCollection fromJson(JSONObject o) { return JsonMapper.collection(o); }
}
