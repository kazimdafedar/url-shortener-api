package com.kazim.urlshortener.service;

import com.kazim.urlshortener.config.AsyncConfig.AppProperties;
import com.kazim.urlshortener.domain.ClickEvent;
import com.kazim.urlshortener.repository.ClickEventRepository;
import com.kazim.urlshortener.util.IpHasher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClickEventService {

    private static final Logger log = LoggerFactory.getLogger(ClickEventService.class);

    private final ClickEventRepository clickEventRepository;
    private final AppProperties appProperties;

    public ClickEventService(ClickEventRepository clickEventRepository, AppProperties appProperties) {
        this.clickEventRepository = clickEventRepository;
        this.appProperties = appProperties;
    }

    @Async("clickEventExecutor")
    @Transactional
    public void recordClickAsync(String shortCode, String referrer, String userAgent, String clientIp) {
        try {
            ClickEvent event = new ClickEvent();
            event.setShortCode(shortCode);
            event.setReferrer(referrer);
            event.setUserAgent(userAgent);
            event.setIpHash(IpHasher.hash(clientIp, appProperties.ipHashSalt()));
            clickEventRepository.save(event);
        } catch (Exception ex) {
            log.error("Failed to record click for {}: {}", shortCode, ex.getMessage());
        }
    }
}
