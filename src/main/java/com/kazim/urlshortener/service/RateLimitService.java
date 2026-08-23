package com.kazim.urlshortener.service;

import com.kazim.urlshortener.config.AsyncConfig.AppProperties;
import com.kazim.urlshortener.exception.RateLimitExceededException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class RateLimitService {

    private static final Logger log = LoggerFactory.getLogger(RateLimitService.class);
    private static final String KEY_PREFIX = "ratelimit:shorten:";

    private final StringRedisTemplate redisTemplate;
    private final AppProperties appProperties;

    public RateLimitService(StringRedisTemplate redisTemplate, AppProperties appProperties) {
        this.redisTemplate = redisTemplate;
        this.appProperties = appProperties;
    }

    public void checkShortenLimit(String clientKey) {
        String key = KEY_PREFIX + clientKey;
        try {
            Long count = redisTemplate.opsForValue().increment(key);
            if (count != null && count == 1L) {
                redisTemplate.expire(key, Duration.ofMinutes(1));
            }
            if (count != null && count > appProperties.shortenPerMinute()) {
                throw new RateLimitExceededException();
            }
        } catch (RateLimitExceededException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Rate limit check failed — allowing request: {}", ex.getMessage());
        }
    }
}
