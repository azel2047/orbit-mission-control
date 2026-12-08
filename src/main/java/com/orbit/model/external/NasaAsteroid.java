package com.orbit.model.external;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Real Near-Earth Asteroid / Small-Body record from NASA NeoWs and JPL SBDB. */
public record NasaAsteroid(
        long asteroidId,
        String externalId,
        String name,
        String designation,
        String orbitClass,
        BigDecimal diameterMinKm,
        BigDecimal diameterMaxKm,
        BigDecimal relativeVelocityKps,
        BigDecimal missDistanceKm,
        LocalDate closeApproachDate,
        boolean potentiallyHazardous,
        BigDecimal orbitalPeriodDays,
        BigDecimal eccentricity,
        BigDecimal semiMajorAxisAu,
        String dataSource,
        String sourceUrl,
        LocalDateTime retrievedAt,
        LocalDateTime updatedAt
) {
    public String formattedDiameter() {
        if (diameterMinKm == null && diameterMaxKm == null) return "—";
        if (diameterMinKm != null && diameterMaxKm != null) {
            return String.format("%.3f–%.3f km", diameterMinKm.doubleValue(), diameterMaxKm.doubleValue());
        }
        BigDecimal v = diameterMaxKm != null ? diameterMaxKm : diameterMinKm;
        return String.format("%.3f km", v.doubleValue());
    }
}
