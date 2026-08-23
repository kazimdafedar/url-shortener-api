package com.kazim.urlshortener.controller;

import com.kazim.urlshortener.dto.CreateUrlRequest;
import com.kazim.urlshortener.dto.UrlResponse;
import com.kazim.urlshortener.dto.UrlStatsResponse;
import com.kazim.urlshortener.service.AnalyticsService;
import com.kazim.urlshortener.service.UrlShorteningService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/urls")
public class UrlController {

    private final UrlShorteningService urlShorteningService;
    private final AnalyticsService analyticsService;

    public UrlController(UrlShorteningService urlShorteningService, AnalyticsService analyticsService) {
        this.urlShorteningService = urlShorteningService;
        this.analyticsService = analyticsService;
    }

    @PostMapping
    public ResponseEntity<UrlResponse> shorten(
            @Valid @RequestBody CreateUrlRequest request,
            @RequestHeader(value = "X-API-Key", required = false) String apiKey,
            HttpServletRequest httpRequest
    ) {
        String ownerId = apiKey != null && !apiKey.isBlank() ? apiKey : null;
        UrlResponse response = urlShorteningService.shorten(request, ownerId, clientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{shortCode}")
    public UrlResponse getMetadata(@PathVariable String shortCode) {
        return urlShorteningService.getMetadata(shortCode);
    }

    @GetMapping("/{shortCode}/stats")
    public UrlStatsResponse getStats(@PathVariable String shortCode) {
        return analyticsService.getStats(shortCode);
    }

    @DeleteMapping("/{shortCode}")
    public ResponseEntity<Void> delete(@PathVariable String shortCode) {
        urlShorteningService.delete(shortCode);
        return ResponseEntity.noContent().build();
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
