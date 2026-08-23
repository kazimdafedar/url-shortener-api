package com.kazim.urlshortener.repository;

import com.kazim.urlshortener.domain.ClickEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ClickEventRepository extends JpaRepository<ClickEvent, Long> {

    long countByShortCode(String shortCode);

    @Query("SELECT COUNT(DISTINCT c.ipHash) FROM ClickEvent c WHERE c.shortCode = :shortCode")
    long countUniqueByShortCode(@Param("shortCode") String shortCode);

    ClickEvent findFirstByShortCodeOrderByClickedAtDesc(String shortCode);

    List<ClickEvent> findByShortCodeOrderByClickedAtDesc(String shortCode);
}
