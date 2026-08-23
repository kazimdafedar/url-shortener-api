package com.kazim.urlshortener.service;

import com.kazim.urlshortener.domain.ClickEvent;
import com.kazim.urlshortener.dto.UrlStatsResponse;
import com.kazim.urlshortener.repository.ClickEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AnalyticsService {

    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneOffset.UTC);

    private final ClickEventRepository clickEventRepository;
    private final UrlShorteningService urlShorteningService;

    public AnalyticsService(ClickEventRepository clickEventRepository, UrlShorteningService urlShorteningService) {
        this.clickEventRepository = clickEventRepository;
        this.urlShorteningService = urlShorteningService;
    }

    @Transactional(readOnly = true)
    public UrlStatsResponse getStats(String shortCode) {
        urlShorteningService.findActiveShortUrl(shortCode);

        long clicks = clickEventRepository.countByShortCode(shortCode);
        long uniqueClicks = clickEventRepository.countUniqueByShortCode(shortCode);
        ClickEvent lastEvent = clickEventRepository.findFirstByShortCodeOrderByClickedAtDesc(shortCode);
        Instant lastClicked = lastEvent != null ? lastEvent.getClickedAt() : null;

        List<ClickEvent> events = clickEventRepository.findByShortCodeOrderByClickedAtDesc(shortCode);
        Map<String, Long> clicksByDay = aggregateClicksByDay(events);
        List<UrlStatsResponse.ReferrerCount> topReferrers = aggregateTopReferrers(events);

        return new UrlStatsResponse(shortCode, clicks, uniqueClicks, lastClicked, clicksByDay, topReferrers);
    }

    private Map<String, Long> aggregateClicksByDay(List<ClickEvent> events) {
        return events.stream()
                .collect(Collectors.groupingBy(
                        event -> DAY_FORMAT.format(event.getClickedAt()),
                        LinkedHashMap::new,
                        Collectors.counting()
                ));
    }

    private List<UrlStatsResponse.ReferrerCount> aggregateTopReferrers(List<ClickEvent> events) {
        Map<String, Long> counts = events.stream()
                .collect(Collectors.groupingBy(
                        event -> event.getReferrer() == null || event.getReferrer().isBlank() ? "direct" : event.getReferrer(),
                        Collectors.counting()
                ));

        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(10)
                .map(entry -> new UrlStatsResponse.ReferrerCount(entry.getKey(), entry.getValue()))
                .toList();
    }
}
