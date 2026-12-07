package com.incidentiq.notification.domain.service;

import com.incidentiq.notification.domain.exception.NotificationValidationException;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.Set;

/**
 * Enforces SSRF protection on Slack/Webhook target URLs:
 * <ul>
 *   <li>Requires {@code https://} (optionally {@code http://} when test override explicitly allows)</li>
 *   <li>Rejects embedded userinfo ({@code user:pass@host})</li>
 *   <li>Rejects loopback, link-local (including 169.254.169.254 metadata), site-local/RFC-1918,
 *       multicast, wildcard, and IPv6 ULA/link-local addresses across DNS resolution</li>
 * </ul>
 */
public final class WebhookUrlValidator {

    private static final Set<String> BLOCKED_HOSTNAMES = Set.of(
            "localhost",
            "localhost.localdomain",
            "metadata.google.internal",
            "metadata",
            "169.254.169.254",
            "0.0.0.0",
            "::1"
    );

    private WebhookUrlValidator() {
    }

    public static URI validateAndParse(String rawUrl, boolean allowPrivateTargets, boolean resolveDns) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new NotificationValidationException("Target URL must not be blank");
        }
        URI uri;
        try {
            uri = URI.create(rawUrl.trim());
        } catch (IllegalArgumentException ex) {
            throw new NotificationValidationException("Malformed target URL");
        }

        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!"https".equals(scheme) && !(allowPrivateTargets && "http".equals(scheme))) {
            throw new NotificationValidationException("Target URL must use HTTPS");
        }
        if (uri.getUserInfo() != null) {
            throw new NotificationValidationException("Target URL must not include embedded credentials");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new NotificationValidationException("Target URL must specify a valid host");
        }

        String normalizedHost = host.toLowerCase(Locale.ROOT);
        if (!allowPrivateTargets) {
            if (BLOCKED_HOSTNAMES.contains(normalizedHost)
                    || normalizedHost.endsWith(".local")
                    || normalizedHost.endsWith(".internal")
                    || normalizedHost.endsWith(".localhost")) {
                throw new NotificationValidationException("Target host is not permitted");
            }
            if (isLiteralPrivateIp(normalizedHost)) {
                throw new NotificationValidationException("Private, loopback, or metadata IP targets are not permitted");
            }
            if (resolveDns) {
                try {
                    InetAddress[] resolved = InetAddress.getAllByName(host);
                    if (resolved.length == 0) {
                        throw new NotificationValidationException("Target host failed DNS resolution");
                    }
                    for (InetAddress address : resolved) {
                        if (isDisallowedAddress(address)) {
                            throw new NotificationValidationException("Target host resolves to a restricted network address");
                        }
                    }
                } catch (UnknownHostException ex) {
                    throw new NotificationValidationException("Target host could not be resolved");
                }
            }
        }
        return uri;
    }

    public static boolean isDisallowedAddress(InetAddress addr) {
        if (addr == null) {
            return true;
        }
        if (addr.isAnyLocalAddress()
                || addr.isLoopbackAddress()
                || addr.isLinkLocalAddress()
                || addr.isSiteLocalAddress()
                || addr.isMulticastAddress()) {
            return true;
        }
        byte[] bytes = addr.getAddress();
        if (bytes.length == 4) {
            int b0 = bytes[0] & 0xFF;
            int b1 = bytes[1] & 0xFF;
            // CGNAT 100.64.0.0/10
            if (b0 == 100 && b1 >= 64 && b1 <= 127) {
                return true;
            }
            // Benchmark/reserved 0.0.0.0/8, 198.18.0.0/15, 169.254.0.0/16
            if (b0 == 0 || (b0 == 169 && b1 == 254) || (b0 == 198 && (b1 == 18 || b1 == 19))) {
                return true;
            }
        } else if (bytes.length == 16) {
            int first = bytes[0] & 0xFF;
            // IPv6 Unique Local Address fc00::/7
            if ((first & 0xFE) == 0xFC) {
                return true;
            }
        }
        return false;
    }

    private static boolean isLiteralPrivateIp(String host) {
        String clean = host.startsWith("[") && host.endsWith("]") ? host.substring(1, host.length() - 1) : host;
        if (clean.matches("\\d+\\.\\d+\\.\\d+\\.\\d+") || clean.contains(":")) {
            try {
                InetAddress addr = InetAddress.getByName(clean);
                return isDisallowedAddress(addr);
            } catch (UnknownHostException ex) {
                return true;
            }
        }
        return false;
    }
}
