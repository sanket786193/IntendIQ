package com.incidentiq.service.application.port.out;

import com.incidentiq.service.domain.model.ServiceEnvironment;
import java.util.Optional;

public interface ServiceCredentialCryptoPort {

    GeneratedKeyMaterial generate(ServiceEnvironment environment);

    Optional<ParsedApiKey> parseApiKey(String rawApiKey);

    boolean matchesSecret(String rawSecret, String expectedSecretHash);

    record GeneratedKeyMaterial(
            String keyIdentifier,
            String displayPrefix,
            String fullApiKey,
            String secretHash
    ) {
        @Override
        public String toString() {
            return "GeneratedKeyMaterial{displayPrefix='" + displayPrefix + "'}";
        }
    }

    record ParsedApiKey(String keyIdentifier, String rawSecret) {
        @Override
        public String toString() {
            return "ParsedApiKey{keyIdentifier='" + keyIdentifier + "'}";
        }
    }
}
