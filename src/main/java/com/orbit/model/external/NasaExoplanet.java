package com.orbit.model.external;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Real confirmed exoplanet record from NASA Exoplanet Archive (Caltech/IPAC TAP). */
public record NasaExoplanet(
        long exoplanetId,
        String externalId,
        String planetName,
        String hostStar,
        BigDecimal radiusEarth,
        BigDecimal massEarth,
        BigDecimal orbitalPeriodDays,
        Integer discoveryYear,
        String discoveryMethod,
        String dataSource,
        String sourceUrl,
        LocalDateTime retrievedAt,
        LocalDateTime updatedAt
) {}
