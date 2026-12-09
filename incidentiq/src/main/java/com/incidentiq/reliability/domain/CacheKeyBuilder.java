package com.incidentiq.reliability.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Constructs deterministic, versioned, project-scoped, bounded Redis cache keys.
 * Prevents cross-project collisions, ambiguous delimiters, and secret/PII leakage in key names.
 */
public final class CacheKeyBuilder {

    public static final String KEY_VERSION = "v1";
    private static final int MAX_KEY_LENGTH = 180;

    private CacheKeyBuilder() {
    }

    public static String projectMetadata(UUID projectId) {
        Objects.requireNonNull(projectId, "projectId must not be null");
        return bound("incidentiq:" + KEY_VERSION + ":project:" + projectId + ":metadata");
    }

    public static String serviceMetadata(UUID projectId, UUID serviceId) {
        Objects.requireNonNull(projectId, "projectId must not be null");
        Objects.requireNonNull(serviceId, "serviceId must not be null");
        return bound("incidentiq:" + KEY_VERSION + ":project:" + projectId + ":service:" + serviceId);
    }

    public static String dashboardOverview(UUID projectId, UUID userScopeOrNull, Map<String, ?> filters) {
        Objects.requireNonNull(projectId, "projectId must not be null");
        String scope = userScopeOrNull != null ? ":u:" + userScopeOrNull : "";
        return bound("incidentiq:" + KEY_VERSION + ":project:" + projectId + scope + ":dashboard:" + hashFilters(filters));
    }

    public static String incidentStatistics(UUID projectId, Map<String, ?> filters) {
        Objects.requireNonNull(projectId, "projectId must not be null");
        return bound("incidentiq:" + KEY_VERSION + ":project:" + projectId + ":incident-statistics:" + hashFilters(filters));
    }

    public static String detectionRule(UUID projectId, UUID ruleId, int revision) {
        Objects.requireNonNull(projectId, "projectId must not be null");
        Objects.requireNonNull(ruleId, "ruleId must not be null");
        if (revision < 0) {
            throw new IllegalArgumentException("revision must be >= 0");
        }
        return bound("incidentiq:" + KEY_VERSION + ":project:" + projectId + ":detection-rule:" + ruleId + ":r" + revision);
    }

    public static String projectInvalidationPattern(UUID projectId) {
        Objects.requireNonNull(projectId, "projectId must not be null");
        return "incidentiq:" + KEY_VERSION + ":project:" + projectId + ":*";
    }

    public static String hashFilters(Map<String, ?> filters) {
        if (filters == null || filters.isEmpty()) {
            return "default";
        }
        TreeMap<String, String> sorted = new TreeMap<>();
        for (Map.Entry<String, ?> entry : filters.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                sorted.put(entry.getKey().trim(), String.valueOf(entry.getValue()).trim());
            }
        }
        String canonical = sorted.toString();
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).substring(0, 16);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private static String bound(String key) {
        return key.length() <= MAX_KEY_LENGTH ? key : key.substring(0, MAX_KEY_LENGTH);
    }
}
