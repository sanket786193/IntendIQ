package com.incidentiq.incident.application.usecase;

import com.incidentiq.incident.domain.exception.InvalidIncidentInputException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

public final class IncidentCursorCodec {

    private IncidentCursorCodec() {
    }

    public static String encode(Instant timestamp, UUID id) {
        if (timestamp == null || id == null) {
            return null;
        }
        String raw = timestamp.getEpochSecond() + ":" + timestamp.getNano() + ":" + id;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    public static CursorPoint decode(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return null;
        }
        try {
            String decoded = new String(Base64.getUrlDecoder().decode(cursor.trim()), StandardCharsets.UTF_8);
            String[] parts = decoded.split(":");
            if (parts.length != 3) {
                throw new InvalidIncidentInputException("Invalid pagination cursor");
            }
            long sec = Long.parseLong(parts[0]);
            int nano = Integer.parseInt(parts[1]);
            UUID id = UUID.fromString(parts[2]);
            return new CursorPoint(Instant.ofEpochSecond(sec, nano), id);
        } catch (IllegalArgumentException ex) {
            throw new InvalidIncidentInputException("Invalid pagination cursor");
        }
    }

    public record CursorPoint(Instant timestamp, UUID id) {
    }
}
