package com.icl.droidpostman.domain.model;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class ApiRequest {
    public static final String[] METHODS = {"GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS"};

    public String id = UUID.randomUUID().toString();
    public String name = "";
    /** Optional nested folder path separated by " / ", e.g. "Auth / V2". */
    public String folder = "";
    public String method = "GET";
    public String url = "";
    public List<KeyValue> params = new ArrayList<>();
    public List<KeyValue> headers = new ArrayList<>();
    public AuthType authType = AuthType.NONE;
    public String authA = "";
    public String authB = "";
    public BodyType bodyType = BodyType.NONE;
    public String body = "";
    /** Rows for FORM and MULTIPART bodies. */
    public List<KeyValue> form = new ArrayList<>();
    public int timeoutSec = 30;
    public boolean followRedirects = true;
    /** Optional newline-separated assertions evaluated in Collection Runner and request viewer. */
    public String assertions = "";
    public long createdAt = System.currentTimeMillis();

    public ApiRequest copy() {
        ApiRequest c = new ApiRequest();
        c.id = id;
        c.name = name;
        c.folder = folder == null ? "" : folder;
        c.method = method;
        c.url = url;
        c.params = copyList(params);
        c.headers = copyList(headers);
        c.authType = authType;
        c.authA = authA;
        c.authB = authB;
        c.bodyType = bodyType;
        c.body = body;
        c.form = copyList(form);
        c.timeoutSec = timeoutSec;
        c.followRedirects = followRedirects;
        c.assertions = assertions == null ? "" : assertions;
        c.createdAt = createdAt;
        return c;
    }

    public String displayName() {
        return name != null && !name.trim().isEmpty() ? name : (url.isEmpty() ? "(empty)" : url);
    }

    public static List<KeyValue> copyList(List<KeyValue> src) {
        List<KeyValue> out = new ArrayList<>();
        for (KeyValue kv : src) out.add(new KeyValue(kv.key, kv.value, kv.enabled, kv.file, kv.secret));
        return out;
    }
}
