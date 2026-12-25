package com.icl.droidpostman.domain.gateway;

import com.icl.droidpostman.domain.model.Environment;
import java.io.IOException;

/** Converts an environment to and from an exportable JSON representation. */
public interface EnvironmentCodec {
    String encode(Environment environment, boolean includeSecrets);

    Environment decode(String text) throws IOException;
}
