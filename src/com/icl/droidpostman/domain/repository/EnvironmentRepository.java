package com.icl.droidpostman.domain.repository;

import com.icl.droidpostman.domain.model.Environment;
import java.util.List;

public interface EnvironmentRepository {
    List<Environment> all();

    void save(Environment environment);

    void delete(String id);

    /** Active environment, or null when none is selected. */
    Environment active();

    String activeId();

    void setActive(String idOrNull);
}
