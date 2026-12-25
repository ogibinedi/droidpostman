package com.icl.droidpostman.domain.repository;

import com.icl.droidpostman.domain.model.RequestCollection;
import java.util.List;

public interface CollectionRepository {
    List<RequestCollection> all();

    void save(RequestCollection collection);

    void delete(String id);
}
