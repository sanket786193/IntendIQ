package com.incidentiq.reliability.infrastructure.ratelimit;

import com.incidentiq.reliability.application.port.TrustedClientIpPort;
import com.incidentiq.reliability.infrastructure.config.ReliabilityProperties;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.util.List;

/**
 * Resolves the real client IP address safely by walking X-Forwarded-For from right to left
 * and trusting forwarded hops only when the immediate peer belongs to configured proxy CIDRs.
 */
@Component
public class TrustedProxyClientIpResolver implements TrustedClientIpPort {

    private final ReliabilityProperties properties;

    public TrustedProxyClientIpResolver(ReliabilityProperties properties) {
        this.properties = properties;
    }

    @Override
    public String resolveClientIp(String remoteAddress, String xForwardedForHeader, String xRealIpHeader) {
        String normalizedRemote = normalizeIp(remoteAddress);
        if (normalizedRemote.isBlank()) {
            return "unknown";
        }
        if (!isTrustedProxy(normalizedRemote)) {
            return normalizedRemote;
        }

        if (xForwardedForHeader != null && !xForwardedForHeader.isBlank()) {
            String[] parts = xForwardedForHeader.split(",");
            for (int i = parts.length - 1; i >= 0; i--) {
                String candidate = normalizeIp(parts[i]);
                if (candidate.isBlank()) {
                    continue;
                }
                if (!isTrustedProxy(candidate) || i == 0) {
                    return candidate;
                }
            }
        }

        String normalizedRealIp = normalizeIp(xRealIpHeader);
        return normalizedRealIp.isBlank() ? normalizedRemote : normalizedRealIp;
    }

    boolean isTrustedProxy(String ip) {
        List<String> trusted = properties.getTrustedProxies();
        if (trusted == null || trusted.isEmpty()) {
            return false;
        }
        InetAddress candidate = parseIp(ip);
        if (candidate == null) {
            return false;
        }
        for (String rule : trusted) {
            if (matchesCidrOrIp(candidate, rule)) {
                return true;
            }
        }
        return false;
    }

    private boolean matchesCidrOrIp(InetAddress target, String rule) {
        if (rule == null || rule.isBlank()) {
            return false;
        }
        String trimmed = rule.trim();
        int slashIndex = trimmed.indexOf('/');
        if (slashIndex < 0) {
            InetAddress exact = parseIp(trimmed);
            return exact != null && java.util.Arrays.equals(exact.getAddress(), target.getAddress());
        }
        String baseIp = trimmed.substring(0, slashIndex);
        int prefixLength;
        try {
            prefixLength = Integer.parseInt(trimmed.substring(slashIndex + 1));
        } catch (NumberFormatException ex) {
            return false;
        }
        InetAddress network = parseIp(baseIp);
        if (network == null) {
            return false;
        }
        byte[] targetBytes = target.getAddress();
        byte[] networkBytes = network.getAddress();
        if (targetBytes.length != networkBytes.length || prefixLength < 0 || prefixLength > targetBytes.length * 8) {
            return false;
        }
        int fullBytes = prefixLength / 8;
        int remainderBits = prefixLength % 8;
        for (int i = 0; i < fullBytes; i++) {
            if (targetBytes[i] != networkBytes[i]) {
                return false;
            }
        }
        if (remainderBits > 0) {
            int mask = 0xFF << (8 - remainderBits);
            return (targetBytes[fullBytes] & mask) == (networkBytes[fullBytes] & mask);
        }
        return true;
    }

    private InetAddress parseIp(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String candidate = normalizeIp(raw);
        if (candidate.isBlank()) {
            return null;
        }
        // Only resolve numeric literals; avoid DNS lookups in request paths.
        if (!isNumericIpLiteral(candidate)) {
            return null;
        }
        try {
            return InetAddress.getByName(candidate);
        } catch (Exception ex) {
            return null;
        }
    }

    private boolean isNumericIpLiteral(String value) {
        boolean hasDot = value.indexOf('.') >= 0;
        boolean hasColon = value.indexOf(':') >= 0;
        if (!hasDot && !hasColon) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            boolean valid = (ch >= '0' && ch <= '9')
                    || (ch >= 'a' && ch <= 'f')
                    || (ch >= 'A' && ch <= 'F')
                    || ch == '.'
                    || ch == ':';
            if (!valid) {
                return false;
            }
        }
        return true;
    }

    private String normalizeIp(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
            trimmed = trimmed.substring(1, trimmed.length() - 1);
        }
        // Strip port from IPv4:port if present.
        int colon = trimmed.indexOf(':');
        if (colon > 0 && trimmed.indexOf(':', colon + 1) < 0 && trimmed.indexOf('.') >= 0) {
            trimmed = trimmed.substring(0, colon);
        }
        return trimmed;
    }
}
