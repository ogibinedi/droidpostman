package com.icl.droidpostman.domain.model;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class RequestCollection {
    public String id = UUID.randomUUID().toString();
    public String name;
    public List<ApiRequest> requests = new ArrayList<>();
    /** Collection-level variables imported from Postman v2.1. */
    public List<KeyValue> variables = new ArrayList<>();

    public RequestCollection(String name) {
        this.name = name;
    }

    public void upsert(ApiRequest r) {
        for (int i = 0; i < requests.size(); i++) {
            if (requests.get(i).id.equals(r.id)) {
                requests.set(i, r);
                return;
            }
        }
        requests.add(r);
    }
}
