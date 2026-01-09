package com.shortlink.repository;

import com.shortlink.model.ShortLink;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ShortLinkRepository extends JpaRepository<ShortLink, Long> {

    Optional<ShortLink> findByShortCode(String shortCode);

    List<ShortLink> findByUserId(UUID userId);

    boolean existsByShortCode(String shortCode);

    @Query("SELECT s FROM ShortLink s WHERE s.expiresAt < :now")
    List<ShortLink> findExpiredLinks(@Param("now") LocalDateTime now);

    @Modifying
    @Query("DELETE FROM ShortLink s WHERE s.expiresAt < :now")
    void deleteExpiredLinks(@Param("now") LocalDateTime now);
}

