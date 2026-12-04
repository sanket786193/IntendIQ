package com.incidentiq.ingestion.application.pipeline;

import com.incidentiq.ingestion.application.port.out.LogSearchPort.DecodedCursor;
import com.incidentiq.ingestion.domain.exception.InvalidLogQueryException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.UUID;

/**
 * Encodes and strictly validates keyset pagination cursors ({@code occurredAt|id}).
 * Cursors never contain authorization claims and cannot bypass project filters.
 */
public final class LogCursorCodec {

    private LogCursorCodec() {
    }

    public static String encode(Instant occurredAt, UUID id) {
        String raw = occurredAt.toString() + "|" + id.toString();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    public static DecodedCursor decode(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return null;
        }
        try {
            byte[] decoded = Base64.getUrlDecoder().decode(cursor.trim());
            String raw = new String(decoded, StandardCharsets.UTF_8);
            int sep = raw.indexOf('|');
            if (sep <= 0 || sep == raw.length() - 1) {
                throw new InvalidLogQueryException("Malformed pagination cursor");
            }
            Instant occurredAt = Instant.parse(raw.substring(0, sep));
            UUID id = UUID.fromString(raw.substring(sep + 1));
            return new DecodedCursor(occurredAt, id);
        } catch (IllegalArgumentException | DateTimeParseException ex) {
            throw new InvalidLogQueryException("Malformed pagination cursor");
        }
    }
}
