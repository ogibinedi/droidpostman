package com.icl.droidpostman.domain.model;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class Environment {
    public String id = UUID.randomUUID().toString();
    public String name;
    public List<KeyValue> vars = new ArrayList<>();

    public Environment(String name) {
        this.name = name;
    }
}
