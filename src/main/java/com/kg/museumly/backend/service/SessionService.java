package com.kg.museumly.backend.service;

import com.kg.museumly.backend.entity.RefreshToken;
import com.kg.museumly.backend.entity.User;
import com.kg.museumly.backend.exception.ApiException;
import com.kg.museumly.backend.repository.RefreshTokenRepository;
import com.kg.museumly.backend.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

// Refresh-token sessions. Its own bean so @Transactional goes through Spring's proxy;
// AuthService calls it after the Google check and signup, which stay outside this transaction.
@Service
public class SessionService {

    private static final Logger log = LoggerFactory.getLogger(SessionService.class);

    public record NewRefreshToken(String rawToken, Instant expiresAt) {}
    public record RotatedSession(UUID userId, NewRefreshToken newRefreshToken) {}
    private static final int TOKEN_BYTES = 32; // 256 bits

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final Clock clock;
    private final Duration inactivity;
    private final SecureRandom secureRandom = new SecureRandom(); // thread-safe, one per service is enough

    public SessionService(
            UserRepository userRepository,
           RefreshTokenRepository refreshTokenRepository,
           Clock clock,
            @Value("${refresh-token.inactivity}") Duration inactivity
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.clock = clock;
        this.inactivity = inactivity;
    }

    // Locks and re-reads the user, applies the Google profile, opens a new session.
    // A user deleted since signup is never re-inserted: the locked read finds nothing and login fails.
    @Transactional
    public NewRefreshToken openSession(UUID userId, String displayName, String pictureUrl)
    {
        Optional<User> locked = userRepository.findByIdForUpdate(userId);
        if (locked.isEmpty()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "USER_NOT_FOUND", "User no longer exists");
        }
        User user = locked.get();
        user.updateProfile(displayName, pictureUrl); // managed entity: written at commit, no save() needed
        return insertToken(userId, UUID.randomUUID(), clock.instant()); // new login = new session
    }

    // Empty = rejected. Never throws for a bad token: an exception would roll back the revocation.
    // find owner → lock → read token → check → swap.
    @Transactional
    public Optional<RotatedSession> rotate(String rawToken)
    {
        String hash = sha256Hex(rawToken);
        Optional<UUID> userId = refreshTokenRepository.findUserIdByTokenHash(hash);
        // findByIdForUpdate locks the row, so other refreshes for this user wait here
        if(userId.isEmpty() || userRepository.findByIdForUpdate(userId.get()).isEmpty())
        {
            return Optional.empty();
        }
        // Read after the lock, so a parallel refresh of the same token is already visible.
        Optional<RefreshToken> found = refreshTokenRepository.findByTokenHash(hash);
        if(found.isEmpty())
        {
            return Optional.empty();
        }
        RefreshToken current = found.get();
        Instant now = clock.instant();
        if( current.getConsumedAt() != null )
        {
            int revoked = refreshTokenRepository.revokeLiveToken(current.getSessionId(), now);
            log.warn("Refresh token reused, session {} closed ({} live token)", current.getSessionId(), revoked);
            return Optional.empty();
        }
        if (current.getRevokedAt() != null || !now.isBefore(current.getExpiresAt())) {
            return Optional.empty();
        }
        // mark old token used
        current.consume(now);
        // send update to db
        refreshTokenRepository.flush(); // UPDATE before the INSERT below, or the one-live-token index fails
        NewRefreshToken next = insertToken(current.getUserId(), current.getSessionId(), now);
        return Optional.of(new RotatedSession(current.getUserId(), next));
    }

    // Saves a new token for a new or existing session. Only the hash is stored; the raw token is returned once, for the app.
    // Call it inside a transaction that already holds the user lock.
    private NewRefreshToken insertToken(UUID userId, UUID sessionId, Instant now) {
        Instant expiresAt = now.plus(inactivity);
        String rawToken = newRawToken();
        refreshTokenRepository.save(new RefreshToken(
                UUID.randomUUID(), userId, sessionId, sha256Hex(rawToken), now, expiresAt));
        return new NewRefreshToken(rawToken, expiresAt);
    }


    // base64url without padding: 43 characters, safe in JSON and URLs.
    private String newRawToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    // Fast hash is enough: the input is 256 random bits, not a guessable password.
    static String sha256Hex(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by every JVM", e);
        }
    }

    // Ends the login this token belongs to. Other devices keep their own sessions.
    @Transactional
    public void endSession(String rawToken)
    {
        // The table stores only hashes, so search by hash.
        Optional<RefreshToken> found = refreshTokenRepository.findByTokenHash(sha256Hex(rawToken));
        if (found.isEmpty())
        {
            return; // unknown token: no login to end
        }
        RefreshToken token = found.get();
        // Wait for a refresh that is running right now, or its new token would survive the logout.
        userRepository.findByIdForUpdate(token.getUserId());
        // By session, not by token: the app may have sent a token that was just swapped.
        refreshTokenRepository.revokeLiveToken(token.getSessionId(), clock.instant());
    }
}
