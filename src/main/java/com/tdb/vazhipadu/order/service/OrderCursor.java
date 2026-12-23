package com.tdb.vazhipadu.order.service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

/**
 * Opaque keyset pagination cursor encoding the deterministic (createdAt, id) sort tuple.
 */
public record OrderCursor(Instant createdAt, long id) {

    public String encode() {
        String raw = createdAt.getEpochSecond() + ":" + createdAt.getNano() + ":" + id;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    public static OrderCursor decode(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Pagination cursor must not be blank");
        }
        try {
            String decoded = new String(Base64.getUrlDecoder().decode(token.trim()), StandardCharsets.UTF_8);
            String[] parts = decoded.split(":");
            if (parts.length != 3) {
                throw new IllegalArgumentException("Malformed pagination cursor");
            }
            long seconds = Long.parseLong(parts[0]);
            int nanos = Integer.parseInt(parts[1]);
            long id = Long.parseLong(parts[2]);
            return new OrderCursor(Instant.ofEpochSecond(seconds, nanos), id);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid pagination cursor");
        }
    }
}
