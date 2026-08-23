package com.kazim.urlshortener.service;

import com.kazim.urlshortener.config.TestRedisConfig;
import com.kazim.urlshortener.domain.ShortUrl;
import com.kazim.urlshortener.dto.CachedUrlEntry;
import com.kazim.urlshortener.repository.ShortUrlRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestRedisConfig.class)
class UrlCacheServiceTest {

    @Autowired
    private UrlCacheService urlCacheService;

    @Autowired
    private ShortUrlRepository shortUrlRepository;

    @BeforeEach
    void clean() {
        shortUrlRepository.deleteAll();
    }

    @Test
    void cachePutAndGet() {
        ShortUrl shortUrl = new ShortUrl();
        shortUrl.setShortCode("cache1");
        shortUrl.setOriginalUrl("https://cached.com");
        shortUrl = shortUrlRepository.save(shortUrl);

        urlCacheService.put(shortUrl);

        Optional<CachedUrlEntry> cached = urlCacheService.get("cache1");
        assertTrue(cached.isPresent());
        assertEquals("https://cached.com", cached.get().originalUrl());
    }

    @Test
    void cacheEvictRemovesEntry() {
        ShortUrl shortUrl = new ShortUrl();
        shortUrl.setShortCode("evict1");
        shortUrl.setOriginalUrl("https://evict.com");
        shortUrlRepository.save(shortUrl);

        urlCacheService.put(shortUrl);
        urlCacheService.evict("evict1");

        assertTrue(urlCacheService.get("evict1").isEmpty());
    }
}
