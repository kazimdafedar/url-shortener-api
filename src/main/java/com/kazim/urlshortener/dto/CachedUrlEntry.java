package com.kazim.urlshortener.dto;

public record CachedUrlEntry(
        String originalUrl,
        String expiresAt
) {
}
