package com.kazim.urlshortener.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kazim.urlshortener.config.AsyncConfig.AppProperties;
import com.kazim.urlshortener.domain.ShortUrl;
import com.kazim.urlshortener.dto.CachedUrlEntry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

@Service
public class UrlCacheService {

    private static final Logger log = LoggerFactory.getLogger(UrlCacheService.class);
    private static final String KEY_PREFIX = "url:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final AppProperties appProperties;

    public UrlCacheService(StringRedisTemplate redisTemplate, ObjectMapper objectMapper, AppProperties appProperties) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.appProperties = appProperties;
    }

    public Optional<CachedUrlEntry> get(String shortCode) {
        try {
            String json = redisTemplate.opsForValue().get(cacheKey(shortCode));
            if (json == null) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(json, CachedUrlEntry.class));
        } catch (Exception ex) {
            log.warn("Redis cache read failed for {} — falling back to database: {}", shortCode, ex.getMessage());
            return Optional.empty();
        }
    }

    public void put(ShortUrl shortUrl) {
        try {
            String expiresAt = shortUrl.getExpiresAt() != null ? shortUrl.getExpiresAt().toString() : null;
            CachedUrlEntry entry = new CachedUrlEntry(shortUrl.getOriginalUrl(), expiresAt);
            String json = objectMapper.writeValueAsString(entry);
            Duration ttl = resolveTtl(shortUrl.getExpiresAt());
            redisTemplate.opsForValue().set(cacheKey(shortUrl.getShortCode()), json, ttl);
        } catch (JsonProcessingException ex) {
            log.warn("Failed to serialize cache entry for {}: {}", shortUrl.getShortCode(), ex.getMessage());
        } catch (Exception ex) {
            log.warn("Redis cache write failed for {} — continuing without cache: {}", shortUrl.getShortCode(), ex.getMessage());
        }
    }

    public void evict(String shortCode) {
        try {
            redisTemplate.delete(cacheKey(shortCode));
        } catch (Exception ex) {
            log.warn("Redis cache eviction failed for {}: {}", shortCode, ex.getMessage());
        }
    }

    private Duration resolveTtl(Instant expiresAt) {
        if (expiresAt != null) {
            Duration untilExpiry = Duration.between(Instant.now(), expiresAt);
            if (!untilExpiry.isNegative() && untilExpiry.getSeconds() < appProperties.cacheTtlSeconds()) {
                return untilExpiry;
            }
        }
        return Duration.ofSeconds(appProperties.cacheTtlSeconds());
    }

    private String cacheKey(String shortCode) {
        return KEY_PREFIX + shortCode;
    }
}
