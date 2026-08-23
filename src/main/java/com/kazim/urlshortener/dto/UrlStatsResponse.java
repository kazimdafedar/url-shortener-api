package com.kazim.urlshortener.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record UrlStatsResponse(
        String shortCode,
        long clicks,
        long uniqueClicks,
        Instant lastClicked,
        Map<String, Long> clicksByDay,
        List<ReferrerCount> topReferrers
) {
    public record ReferrerCount(String referrer, long count) {
    }
}
