package com.icl.droidpostman.domain.gateway;

import com.icl.droidpostman.domain.model.AppUpdate;
import java.io.IOException;

public interface UpdateChecker {
    /** Fetches metadata for the latest published release, or null if no APK asset exists. */
    AppUpdate checkLatest() throws IOException;
}
