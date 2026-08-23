package com.kazim.urlshortener.config;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@TestConfiguration
@Profile("test")
public class TestRedisConfig {

    @Bean
    @Primary
    StringRedisTemplate testStringRedisTemplate() {
        InMemoryRedisStore store = new InMemoryRedisStore();
        StringRedisTemplate template = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);

        when(template.opsForValue()).thenReturn(valueOps);
        when(valueOps.get(anyString())).thenAnswer(inv -> store.get(inv.getArgument(0)));
        doAnswer(inv -> {
            store.set(inv.getArgument(0), inv.getArgument(1), Duration.ofHours(1));
            return null;
        }).when(valueOps).set(anyString(), anyString());
        doAnswer(inv -> {
            store.set(inv.getArgument(0), inv.getArgument(1), inv.getArgument(2));
            return null;
        }).when(valueOps).set(anyString(), anyString(), any(Duration.class));
        when(valueOps.increment(anyString())).thenAnswer(inv -> store.increment(inv.getArgument(0)));
        when(template.expire(anyString(), any(Duration.class))).thenAnswer(inv -> {
            store.expire(inv.getArgument(0), inv.getArgument(1));
            return true;
        });
        when(template.delete(anyString())).thenAnswer(inv -> store.delete(inv.getArgument(0)));
        return template;
    }

    static final class InMemoryRedisStore {
        private final Map<String, String> values = new ConcurrentHashMap<>();
        private final Map<String, Long> counters = new ConcurrentHashMap<>();
        private final Map<String, Long> expirations = new ConcurrentHashMap<>();

        String get(String key) {
            if (isExpired(key)) {
                values.remove(key);
                expirations.remove(key);
                return null;
            }
            return values.get(key);
        }

        void set(String key, String value, Duration ttl) {
            values.put(key, value);
            expirations.put(key, System.nanoTime() + ttl.toNanos());
        }

        Long increment(String key) {
            if (isExpired(key)) {
                counters.remove(key);
                expirations.remove(key);
            }
            return counters.merge(key, 1L, Long::sum);
        }

        void expire(String key, Duration ttl) {
            expirations.put(key, System.nanoTime() + ttl.toNanos());
        }

        Boolean delete(String key) {
            values.remove(key);
            counters.remove(key);
            expirations.remove(key);
            return true;
        }

        private boolean isExpired(String key) {
            Long expiry = expirations.get(key);
            return expiry != null && System.nanoTime() > expiry;
        }
    }
}
