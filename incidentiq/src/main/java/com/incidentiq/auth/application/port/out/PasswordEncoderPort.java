package com.incidentiq.auth.application.port.out;

/**
 * Outbound port isolating password hashing and encoding-parameter upgrade checks.
 */
public interface PasswordEncoderPort {

    String encode(String rawPassword);

    boolean matches(String rawPassword, String encodedPassword);

    boolean upgradeEncoding(String encodedPassword);
}
