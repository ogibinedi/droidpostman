package com.icl.droidpostman.domain.gateway;

import com.icl.droidpostman.domain.model.RequestCollection;
import java.io.IOException;

/** Converts a collection to and from an external file format (Postman v2.1). */
public interface CollectionCodec {
    default String encode(RequestCollection collection) {
        return encode(collection, true);
    }

    String encode(RequestCollection collection, boolean includeSecrets);

    RequestCollection decode(String text) throws IOException;
}
