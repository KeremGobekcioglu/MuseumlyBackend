package com.kg.museumly.backend.repository;

import com.kg.museumly.backend.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    // Only the id, not the entity: Hibernate would hand the same stale object back after the lock.
    @Query("SELECT r.userId FROM RefreshToken r WHERE r.tokenHash = :hash")
    Optional<UUID> findUserIdByTokenHash(@Param("hash") String hash);

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Modifying
    @Query("""
        UPDATE RefreshToken r SET r.revokedAt = :now
        WHERE r.sessionId = :sessionId AND r.consumedAt IS NULL AND r.revokedAt IS NULL
        """)
    int revokeLiveToken(@Param("sessionId") UUID sessionId, @Param("now") Instant now);

    // Deletes every row of a session that has no usable token left.
    // While a session is live, its used tokens stay: we need them to notice reuse.
    // Parantezin içi: aynı oturumda kullanılmamış, iptal edilmemiş ve süresi dolmamış bir token ara.
    @Modifying
    @Query("""
        DELETE FROM RefreshToken r
        WHERE NOT EXISTS (
            SELECT live.id FROM RefreshToken live
            WHERE live.sessionId = r.sessionId
              AND live.consumedAt IS NULL
              AND live.revokedAt IS NULL
              AND live.expiresAt > :now
        )
        """)
    int deleteEndedSessions(@Param("now") Instant now);
}