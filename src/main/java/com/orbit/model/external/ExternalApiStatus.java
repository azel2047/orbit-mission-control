package com.orbit.model.external;

import java.time.LocalDateTime;

/** Live status snapshot for one external NASA/JPL API integration. */
public record ExternalApiStatus(
        String serviceName,
        String displayName,
        String endpoint,
        String state,               // ONLINE, CACHED, RATE_LIMITED, OFFLINE, NEVER_SYNCED
        LocalDateTime lastSuccessAt,
        LocalDateTime lastAttemptAt,
        int cachedRecordCount,
        String lastError
) {}
