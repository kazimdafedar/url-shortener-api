package com.kazim.urlshortener.repository;

import com.kazim.urlshortener.domain.ShortUrl;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ShortUrlRepository extends JpaRepository<ShortUrl, Long> {

    Optional<ShortUrl> findByShortCodeAndDeletedFalse(String shortCode);

    Optional<ShortUrl> findByShortCode(String shortCode);

    Optional<ShortUrl> findByOwnerIdAndOriginalUrlAndDeletedFalse(String ownerId, String originalUrl);

    boolean existsByShortCode(String shortCode);
}
