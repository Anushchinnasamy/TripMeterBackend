package com.tripmeter.shift;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

/** Opaque keyset-pagination cursor over (started_at, id) - the client never parses it. */
record ShiftCursor(Instant startedAt, UUID id) {

    String encode() {
        String raw = startedAt.toEpochMilli() + ":" + id;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    static ShiftCursor decode(String cursor) {
        try {
            String raw = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            int separatorIndex = raw.indexOf(':');
            Instant startedAt = Instant.ofEpochMilli(Long.parseLong(raw.substring(0, separatorIndex)));
            UUID id = UUID.fromString(raw.substring(separatorIndex + 1));
            return new ShiftCursor(startedAt, id);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Invalid cursor", e);
        }
    }
}
