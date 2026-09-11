package com.ebut.transcoding.model;

import java.time.Instant;
import java.util.UUID;

public record JobRecord(
        UUID id,
        String type,
        String status,
        int attempts,
        int maxAttempts,
        String payload,
        String result,
        String error,
        Instant createdAt,
        Instant updatedAt
) {
}
