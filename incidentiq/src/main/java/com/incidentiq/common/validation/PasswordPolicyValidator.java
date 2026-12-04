package com.incidentiq.common.validation;

import java.util.Locale;
import java.util.Set;

/**
 * Pure Java password policy validator aligned with NIST SP 800-63B guidance:
 * enforces generous length (12..128 chars), rejects weak/common passphrases,
 * and avoids arbitrary character-composition rules or silent truncation.
 */
public final class PasswordPolicyValidator {

    public static final int MIN_LENGTH = 12;
    public static final int MAX_LENGTH = 128;

    private static final Set<String> COMMON_WEAK_PASSWORDS = Set.of(
            "password1234",
            "password12345",
            "password123456",
            "123456789012",
            "1234567890123",
            "qwertyuiop12",
            "qwerty123456",
            "letmein12345",
            "admin1234567",
            "incidentiq123",
            "changeme1234",
            "welcome12345",
            "iloveyou1234",
            "aaaaaaaaaaaa"
    );

    private PasswordPolicyValidator() {
    }

    /**
     * Validates a candidate plaintext password.
     *
     * @param password plaintext candidate (never logged)
     * @param email    optional normalized user email to prevent email-derived passwords
     * @return null if valid, or a non-sensitive validation reason if invalid
     */
    public static String validate(String password, String email) {
        if (password == null || password.isBlank()) {
            return "Password must not be blank";
        }
        if (password.length() < MIN_LENGTH || password.length() > MAX_LENGTH) {
            return "Password must be between " + MIN_LENGTH + " and " + MAX_LENGTH + " characters";
        }
        if (password.trim().isEmpty()) {
            return "Password must not consist solely of whitespace";
        }

        String lowered = password.toLowerCase(Locale.ROOT);
        if (COMMON_WEAK_PASSWORDS.contains(lowered)) {
            return "Password is too common; choose a stronger passphrase";
        }
        if (hasSingleRepeatedCharacter(lowered)) {
            return "Password must not consist of a single repeated character";
        }
        if (email != null && !email.isBlank()) {
            String localPart = extractLocalPart(email);
            if (localPart.length() >= 4 && lowered.contains(localPart)) {
                return "Password must not contain your email identifier";
            }
        }
        return null;
    }

    private static boolean hasSingleRepeatedCharacter(String value) {
        char first = value.charAt(0);
        for (int i = 1; i < value.length(); i++) {
            if (value.charAt(i) != first) {
                return false;
            }
        }
        return true;
    }

    private static String extractLocalPart(String email) {
        int atIndex = email.indexOf('@');
        String local = atIndex > 0 ? email.substring(0, atIndex) : email;
        return local.toLowerCase(Locale.ROOT);
    }
}
