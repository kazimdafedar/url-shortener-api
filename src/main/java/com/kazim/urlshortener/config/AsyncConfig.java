package com.kazim.urlshortener.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
@EnableAsync
public class AsyncConfig {

    @Bean(name = "clickEventExecutor")
    Executor clickEventExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(500);
        executor.setThreadNamePrefix("click-event-");
        executor.initialize();
        return executor;
    }

    @Bean
    AppProperties appProperties(
            @Value("${app.base-url}") String baseUrl,
            @Value("${app.cache.ttl-seconds}") long cacheTtlSeconds,
            @Value("${app.rate-limit.shorten-per-minute}") int shortenPerMinute,
            @Value("${app.ip-hash.salt}") String ipHashSalt
    ) {
        return new AppProperties(baseUrl, cacheTtlSeconds, shortenPerMinute, ipHashSalt);
    }

    public record AppProperties(
            String baseUrl,
            long cacheTtlSeconds,
            int shortenPerMinute,
            String ipHashSalt
    ) {
    }
}
