package com.incidentiq.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.incidentiq.common.validation.PasswordPolicyValidator;
import org.junit.jupiter.api.Test;

class PasswordPolicyValidatorTest {

    @Test
    void acceptsLongPassphraseWithoutArbitraryCompositionRules() {
        assertThat(PasswordPolicyValidator.validate("correct horse battery staple", "alice@example.com"))
                .isNull();
    }

    @Test
    void rejectsTooShortOrBlankPasswords() {
        assertThat(PasswordPolicyValidator.validate("short123", "alice@example.com")).isNotNull();
        assertThat(PasswordPolicyValidator.validate("            ", "alice@example.com")).isNotNull();
    }

    @Test
    void rejectsCommonWeakAndRepeatedPasswords() {
        assertThat(PasswordPolicyValidator.validate("password123456", "alice@example.com")).isNotNull();
        assertThat(PasswordPolicyValidator.validate("zzzzzzzzzzzz", "alice@example.com")).isNotNull();
    }

    @Test
    void rejectsPasswordsContainingEmailLocalPart() {
        assertThat(PasswordPolicyValidator.validate("my-alice-secret-passphrase", "alice@example.com"))
                .isNotNull();
    }
}
