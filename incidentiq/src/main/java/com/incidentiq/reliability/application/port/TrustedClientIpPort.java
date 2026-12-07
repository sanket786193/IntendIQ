package com.incidentiq.reliability.application.port;

/**
 * Port for resolving client IP addresses safely behind trusted proxies/load balancers.
 */
public interface TrustedClientIpPort {

    String resolveClientIp(String remoteAddress, String xForwardedForHeader, String xRealIpHeader);
}
