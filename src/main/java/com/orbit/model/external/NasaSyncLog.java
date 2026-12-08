package com.orbit.model.external;

import java.time.LocalDateTime;

/** Audit log entry for an external NASA/JPL synchronization attempt. */
public record NasaSyncLog(
        long syncId,
        String serviceName,
        String status,
        int recordsSynced,
        long durationMs,
        String errorMessage,
        LocalDateTime syncedAt
) {}
