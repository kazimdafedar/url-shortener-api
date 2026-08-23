package com.kazim.urlshortener.service;

import com.kazim.urlshortener.config.AsyncConfig.AppProperties;
import com.kazim.urlshortener.domain.ShortUrl;
import com.kazim.urlshortener.dto.CreateUrlRequest;
import com.kazim.urlshortener.dto.UrlResponse;
import com.kazim.urlshortener.exception.AliasTakenException;
import com.kazim.urlshortener.exception.InvalidUrlException;
import com.kazim.urlshortener.exception.UrlNotFoundException;
import com.kazim.urlshortener.repository.ShortUrlRepository;
import com.kazim.urlshortener.util.Base62Encoder;
import com.kazim.urlshortener.util.UrlValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
public class UrlShorteningService {

    private final ShortUrlRepository shortUrlRepository;
    private final UrlCacheService urlCacheService;
    private final RateLimitService rateLimitService;
    private final AppProperties appProperties;

    public UrlShorteningService(
            ShortUrlRepository shortUrlRepository,
            UrlCacheService urlCacheService,
            RateLimitService rateLimitService,
            AppProperties appProperties
    ) {
        this.shortUrlRepository = shortUrlRepository;
        this.urlCacheService = urlCacheService;
        this.rateLimitService = rateLimitService;
        this.appProperties = appProperties;
    }

    @Transactional
    public UrlResponse shorten(CreateUrlRequest request, String ownerId, String clientIp) {
        rateLimitService.checkShortenLimit(clientIp);

        String normalizedUrl = UrlValidator.normalize(request.originalUrl());
        if (!UrlValidator.isValid(normalizedUrl)) {
            throw new InvalidUrlException("Invalid URL format. Must be a valid http or https URL.");
        }

        String effectiveOwner = ownerId != null ? ownerId : "anonymous";

        if (request.customAlias() == null || request.customAlias().isBlank()) {
            return shortUrlRepository.findByOwnerIdAndOriginalUrlAndDeletedFalse(effectiveOwner, normalizedUrl)
                    .map(this::toResponse)
                    .orElseGet(() -> createNewUrl(normalizedUrl, null, request.expiresInDays(), effectiveOwner));
        }

        String alias = request.customAlias().trim();
        if (shortUrlRepository.existsByShortCode(alias)) {
            throw new AliasTakenException(alias);
        }
        return createNewUrl(normalizedUrl, alias, request.expiresInDays(), effectiveOwner);
    }

    @Transactional(readOnly = true)
    public UrlResponse getMetadata(String shortCode) {
        ShortUrl shortUrl = findActiveShortUrl(shortCode);
        return toResponse(shortUrl);
    }

    @Transactional
    public void delete(String shortCode) {
        ShortUrl shortUrl = shortUrlRepository.findByShortCodeAndDeletedFalse(shortCode)
                .orElseThrow(() -> new UrlNotFoundException(shortCode));
        shortUrl.setDeleted(true);
        shortUrlRepository.save(shortUrl);
        urlCacheService.evict(shortCode);
    }

    private UrlResponse createNewUrl(String originalUrl, String customAlias, Integer expiresInDays, String ownerId) {
        ShortUrl shortUrl = new ShortUrl();
        shortUrl.setOriginalUrl(originalUrl);
        shortUrl.setOwnerId(ownerId);
        if (expiresInDays != null) {
            shortUrl.setExpiresAt(Instant.now().plus(expiresInDays, ChronoUnit.DAYS));
        }
        if (customAlias != null) {
            shortUrl.setShortCode(customAlias);
        }
        shortUrl = shortUrlRepository.saveAndFlush(shortUrl);

        if (customAlias == null) {
            shortUrl.setShortCode(Base62Encoder.encode(shortUrl.getId()));
            shortUrl = shortUrlRepository.save(shortUrl);
        }

        urlCacheService.put(shortUrl);
        return toResponse(shortUrl);
    }

    ShortUrl findActiveShortUrl(String shortCode) {
        ShortUrl shortUrl = shortUrlRepository.findByShortCodeAndDeletedFalse(shortCode)
                .orElseThrow(() -> new UrlNotFoundException(shortCode));
        if (shortUrl.isExpired()) {
            throw new com.kazim.urlshortener.exception.UrlExpiredException(shortCode);
        }
        return shortUrl;
    }

    private UrlResponse toResponse(ShortUrl shortUrl) {
        return new UrlResponse(
                shortUrl.getShortCode(),
                appProperties.baseUrl() + "/" + shortUrl.getShortCode(),
                shortUrl.getOriginalUrl(),
                shortUrl.getExpiresAt(),
                shortUrl.getCreatedAt()
        );
    }
}
