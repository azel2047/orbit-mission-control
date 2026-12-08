package com.orbit.model.external;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Real observer ephemeris & distance computed by NASA JPL Horizons. */
public record NasaPlanetaryPosition(
        long positionId,
        String externalId,
        String bodyCode,
        String bodyName,
        LocalDate observationDate,
        String rightAscension,
        String declination,
        BigDecimal distanceAu,
        BigDecimal distanceKm,
        BigDecimal rangeRateKps,
        String dataSource,
        String sourceUrl,
        LocalDateTime retrievedAt,
        LocalDateTime updatedAt
) {}
