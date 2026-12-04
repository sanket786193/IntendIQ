package com.incidentiq.ingestion.domain.service.sanitization;

import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public final class LogSanitizationPolicy {

    public static final Set<String> DEFAULT_SENSITIVE_KEYS = Set.of(
            "password", "pass", "passwd", "pwd",
            "secret", "client_secret", "clientsecret",
            "apikey", "api_key", "x-api-key", "x-incidentiq-api-key",
            "token", "access_token", "accesstoken", "refresh_token", "refreshtoken", "id_token",
            "authorization", "auth",
            "cookie", "set-cookie", "session", "sessionid", "jsessionid",
            "private_key", "privatekey",
            "connectionstring", "connection_string", "jdbc_url",
            "creditcard", "credit_card", "cardnumber", "card_number", "cvv", "cvc", "pan"
    );

    private final Set<String> sensitiveKeys;

    public LogSanitizationPolicy(Set<String> extraSensitiveKeys) {
        Set<String> merged = new HashSet<>(DEFAULT_SENSITIVE_KEYS);
        if (extraSensitiveKeys != null) {
            for (String key : extraSensitiveKeys) {
                if (key != null && !key.isBlank()) {
                    merged.add(key.trim().toLowerCase(Locale.ROOT));
                }
            }
        }
        this.sensitiveKeys = Collections.unmodifiableSet(merged);
    }

    public static LogSanitizationPolicy defaults() {
        return new LogSanitizationPolicy(Set.of());
    }

    public boolean isSensitiveKey(String key) {
        if (key == null) {
            return false;
        }
        String lower = key.trim().toLowerCase(Locale.ROOT);
        if (sensitiveKeys.contains(lower)) {
            return true;
        }
        for (String sensitive : sensitiveKeys) {
            if (lower.endsWith("_" + sensitive) || lower.endsWith("-" + sensitive)) {
                return true;
            }
        }
        return false;
    }
}
