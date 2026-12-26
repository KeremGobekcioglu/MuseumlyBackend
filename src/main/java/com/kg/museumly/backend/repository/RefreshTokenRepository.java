package com.kg.museumly.backend.repository;

import com.kg.museumly.backend.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

// Step 1 only inserts. Lookups by hash and family revocation come in step 2.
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
}