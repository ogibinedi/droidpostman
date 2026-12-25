package com.icl.droidpostman.domain.gateway;

import java.util.List;

/** Stores and replays HTTP cookies across requests. */
public interface CookieJar {
    /** Returns a Cookie request header value for the given URL, or null when none match. */
    String headerFor(String url);

    /** Parses and stores Set-Cookie response headers received from the given URL. */
    void saveFrom(String url, List<String> setCookieHeaders);

    /** Number of active (non-expired) cookies currently stored. */
    int count();

    /** Human-readable lines for displaying stored cookies. */
    List<String> summary();

    /** Removes all stored cookies. */
    void clear();

    /** Whether cookies should persist across app restarts. */
    default boolean isPersistent() {
        return false;
    }

    /** Enables or disables persisting cookies across app restarts. */
    default void setPersistent(boolean persistent) {}
}
