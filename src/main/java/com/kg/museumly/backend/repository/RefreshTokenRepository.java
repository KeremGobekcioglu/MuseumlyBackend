package com.kg.museumly.backend.repository;

import com.kg.museumly.backend.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

// Step 1 only inserts. Lookups by hash and family revocation come in step 2.
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {
}