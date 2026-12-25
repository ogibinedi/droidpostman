package com.icl.droidpostman.domain.gateway;

import java.io.IOException;
import java.io.InputStream;

/** Reads user-attached files for multipart bodies. */
public interface FileSource {
    InputStream open(String uri) throws IOException;

    String mimeType(String uri);
}
