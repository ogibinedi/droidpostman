package com.icl.droidpostman.domain.repository;

import com.icl.droidpostman.domain.model.ApiRequest;
import java.util.List;

public interface HistoryRepository {
    List<ApiRequest> all();

    void add(ApiRequest request);

    void delete(String id);

    void clear();
}
