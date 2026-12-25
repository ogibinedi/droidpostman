package com.icl.droidpostman.domain.gateway;

import com.icl.droidpostman.domain.model.RequestCollection;
import java.io.IOException;

/** Converts a collection to and from an external file format (Postman v2.1). */
public interface CollectionCodec {
    String encode(RequestCollection collection);

    RequestCollection decode(String text) throws IOException;
}
