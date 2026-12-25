package com.icl.droidpostman.domain.usecase;

import com.icl.droidpostman.domain.gateway.HttpGateway;
import com.icl.droidpostman.domain.model.ApiResponse;
import com.icl.droidpostman.domain.model.KeyValue;
import com.icl.droidpostman.domain.model.PreparedRequest;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Lightweight OAuth 2.0 token fetcher (client_credentials, password, refresh_token). */
public final class OAuth2TokenHelper {
    public static final String[] GRANTS = {"client_credentials", "password", "refresh_token"};

    public static final class TokenRequest {
        public String tokenUrl = "";
        public String grantType = "client_credentials";
        public String clientId = "";
        public String clientSecret = "";
        public String scope = "";
        public String username = "";
        public String password = "";
        public String refreshToken = "";
    }

    public static final class TokenResult {
        public final String accessToken;
        public final String refreshToken;
        public final String expiresIn;
        public final String error;

        private TokenResult(String accessToken, String refreshToken, String expiresIn, String error) {
            this.accessToken = accessToken;
            this.refreshToken = refreshToken;
            this.expiresIn = expiresIn;
            this.error = error;
        }

        public boolean isError() {
            return error != null;
        }
    }

    private OAuth2TokenHelper() {}

    public static String buildFormBody(TokenRequest r) {
        StringBuilder sb = new StringBuilder();
        addParam(sb, "grant_type", r.grantType);
        if ("password".equals(r.grantType)) {
            addParam(sb, "username", r.username);
            addParam(sb, "password", r.password);
        } else if ("refresh_token".equals(r.grantType)) {
            addParam(sb, "refresh_token", r.refreshToken);
        }
        if (!empty(r.clientId)) addParam(sb, "client_id", r.clientId);
        if (!empty(r.clientSecret)) addParam(sb, "client_secret", r.clientSecret);
        if (!empty(r.scope)) addParam(sb, "scope", r.scope);
        return sb.toString();
    }

    public static TokenResult fetch(HttpGateway gateway, TokenRequest r) {
        if (empty(r.tokenUrl)) return new TokenResult(null, null, null, "Token URL is empty");
        List<KeyValue> headers = Arrays.asList(
                new KeyValue("Content-Type", "application/x-www-form-urlencoded", true),
                new KeyValue("Accept", "application/json", true));
        PreparedRequest prep = new PreparedRequest(
                "POST", r.tokenUrl.trim(), headers, buildFormBody(r), null, 30000, true,
                Collections.emptySet());
        ApiResponse res = gateway.execute(prep);
        if (res.isError()) return new TokenResult(null, null, null, res.error);
        return parseTokenResponse(res.code, res.body);
    }

    public static TokenResult parseTokenResponse(int statusCode, String body) {
        String access = AssertionEvaluator.extractJsonValue(body, "$.access_token");
        if (access != null && !access.isEmpty() && statusCode >= 200 && statusCode < 300) {
            String refresh = AssertionEvaluator.extractJsonValue(body, "$.refresh_token");
            String expires = AssertionEvaluator.extractJsonValue(body, "$.expires_in");
            return new TokenResult(access, refresh, expires, null);
        }
        String err = AssertionEvaluator.extractJsonValue(body, "$.error_description");
        if (empty(err)) err = AssertionEvaluator.extractJsonValue(body, "$.error");
        if (empty(err)) err = "HTTP " + statusCode + " (no access_token in response)";
        return new TokenResult(null, null, null, err);
    }

    private static void addParam(StringBuilder sb, String k, String v) {
        if (sb.length() > 0) sb.append('&');
        sb.append(enc(k)).append('=').append(enc(v == null ? "" : v));
    }

    private static boolean empty(String s) {
        return s == null || s.trim().isEmpty();
    }

    private static String enc(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
