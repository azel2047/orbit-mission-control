package com.orbit.model.external;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Real Astronomy Picture of the Day record persisted in {@code nasa_apod_entries}. */
public record NasaApodEntry(
        long apodId,
        String externalId,
        LocalDate apodDate,
        String title,
        String explanation,
        String mediaType,
        String imageUrl,
        String hdImageUrl,
        String copyright,
        String dataSource,
        String sourceUrl,
        LocalDateTime retrievedAt,
        LocalDateTime updatedAt
) {
    /** Best direct image URL for display (prefers hdImageUrl when present). */
    public String displayImageUrl() {
        if (hdImageUrl != null && !hdImageUrl.isBlank()) return hdImageUrl;
        return imageUrl;
    }
}
