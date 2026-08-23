package com.kazim.urlshortener.service;

import com.kazim.urlshortener.domain.ShortUrl;
import com.kazim.urlshortener.dto.CachedUrlEntry;
import com.kazim.urlshortener.exception.UrlExpiredException;
import com.kazim.urlshortener.exception.UrlNotFoundException;
import com.kazim.urlshortener.repository.ShortUrlRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

@Service
public class RedirectService {

    private final UrlCacheService urlCacheService;
    private final ShortUrlRepository shortUrlRepository;
    private final ClickEventService clickEventService;

    public RedirectService(
            UrlCacheService urlCacheService,
            ShortUrlRepository shortUrlRepository,
            ClickEventService clickEventService
    ) {
        this.urlCacheService = urlCacheService;
        this.shortUrlRepository = shortUrlRepository;
        this.clickEventService = clickEventService;
    }

    @Transactional(readOnly = true)
    public String resolveOriginalUrl(String shortCode, String referrer, String userAgent, String clientIp) {
        Optional<CachedUrlEntry> cached = urlCacheService.get(shortCode);
        if (cached.isPresent()) {
            CachedUrlEntry entry = cached.get();
            validateNotExpired(shortCode, entry.expiresAt());
            clickEventService.recordClickAsync(shortCode, referrer, userAgent, clientIp);
            return entry.originalUrl();
        }

        ShortUrl shortUrl = shortUrlRepository.findByShortCodeAndDeletedFalse(shortCode)
                .orElseThrow(() -> new UrlNotFoundException(shortCode));

        if (shortUrl.isExpired()) {
            throw new UrlExpiredException(shortCode);
        }

        urlCacheService.put(shortUrl);
        clickEventService.recordClickAsync(shortCode, referrer, userAgent, clientIp);
        return shortUrl.getOriginalUrl();
    }

    private void validateNotExpired(String shortCode, String expiresAt) {
        if (expiresAt == null || expiresAt.isBlank()) {
            return;
        }
        Instant expiry = Instant.parse(expiresAt);
        if (Instant.now().isAfter(expiry)) {
            throw new UrlExpiredException(shortCode);
        }
    }
}
