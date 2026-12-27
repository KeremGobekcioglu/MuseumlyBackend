package com.kg.museumly.backend.service;

import com.kg.museumly.backend.entity.User;
import com.kg.museumly.backend.exception.ApiException;
import com.kg.museumly.backend.repository.UserRepository;
import org.postgresql.util.PSQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * @Service — same idea as @Entity/@Bean before: it tells Spring “manage this as a bean,”
 * so it can be injected elsewhere (into the controller, later).
 *
 * Constructor injection (private final UserRepository userRepository, set via constructor) —
 * this is how UserService gets a working UserRepository without calling new UserRepository() itself.
 * Spring sees UserService needs a UserRepository in its constructor, finds the proxy bean it generated earlier,
 * and passes it in automatically. final because once constructed, this dependency never changes.
 *
 * findByGoogleSub(googleSub).orElseGet(() -> ...) — this is Optional’s way of saying “if present, use it;
 * if empty, run this fallback and use that instead.” orElseGet (not orElse) is important here: orElse would always
 * construct a new User(...) eagerly, even when one was found, just to throw it away. orElseGet only runs the lambda
 * when actually needed.
 *
 * UUID.randomUUID() in Java, not the database default — this is worth noticing: your SQL has DEFAULT gen_random_uuid(),
 * but since we pass an explicit id into the User constructor, Postgres’s default never fires; it only applies when a column
 * is omitted from the INSERT. Generating it here in Java is fine and common, but it’s the kind of inconsistency worth being
 * aware of — the DB default is effectively dead code right now. Not a bug, just something to know.
 *
 * No UserDto used yet — this method returns the entity, not the DTO. That’s intentional:
 * converting entity → DTO is the controller’s job, not the service’s, so the service stays reusable for non-HTTP callers too.
 */
@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);


    private final UserRepository userRepository;

    private final int memberNumberMin;
    private final int memberNumberMax;
    private final int memberNumberMaxAttempts;

    public UserService(UserRepository userRepository,
                       @Value("${member-number.min}") int memberNumberMin,
                       @Value("${member-number.max}") int memberNumberMax,
                       @Value("${member-number.max-attempts}") int memberNumberMaxAttempts) {
        this.userRepository = userRepository;
        this.memberNumberMin = memberNumberMin;
        this.memberNumberMax = memberNumberMax;
        this.memberNumberMaxAttempts = memberNumberMaxAttempts;
    }

    /**
     * So the dividing line is: the service produces the full, true internal object.
     * The controller decides what subset of that is safe to hand to the outside world
     * and shapes it into a DTO right before returning the HTTP response. That’s the concrete meaning
     * of “controllers return DTOs, never entities” — the conversion happens at the controller boundary, not earlier.
     */
    // Must not run inside an outer @Transactional: each save needs its own transaction,
    // so a UNIQUE violation fails right here and the next attempt starts clean.
    public User findOrCreateByGoogleSub(String googleSub, String email, String displayName, String pictureUrl) {
        Optional<User> existingUser = userRepository.findByGoogleSub(googleSub);
        if (existingUser.isPresent())
        {
            // Profile update moved to SessionService.openSession, under a row lock:
            // saving this detached copy could re-insert a user deleted in between.
            return existingUser.get();
        }
        for(int attempt = 1; attempt<=memberNumberMaxAttempts; attempt++)
        {
            int memberNumber = ThreadLocalRandom.current().nextInt(memberNumberMin, memberNumberMax + 1);
            User newUser = new User(UUID.randomUUID(), googleSub, email, memberNumber,
                    displayName, pictureUrl, Instant.now());
            try {
                User saved = userRepository.saveAndFlush(newUser);
                if (attempt > 3) {
                    log.warn("Member number needed {} attempts in range {}-{}. Range is filling up, expand soon.",
                            attempt, memberNumberMin, memberNumberMax);
                }
                return saved;
            }
            catch (DataIntegrityViolationException e)
            {
                String constraint = violatedConstraint(e);
                if ("users_google_sub_key".equals(constraint)) {
                    // Same person signed up at the same moment: use that row.
                    return userRepository.findByGoogleSub(googleSub).orElseThrow(() -> e);
                }
                if (!"users_member_number_key".equals(constraint)) {
                    throw e; // a different rule failed (e.g. email NOT NULL): not a retry case
                }
                // Otherwise the member number was taken: try another one.
            }
        }
        log.error("No free member number after {} attempts in range {}-{}. Expand member-number range.",
                memberNumberMaxAttempts, memberNumberMin, memberNumberMax);
        throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "MEMBER_NUMBER_UNAVAILABLE",
                "Could not assign a member number");
    }
    // Postgres sends the constraint name as its own field, which is never translated.
    // Hibernate's getConstraintName() searches the message text instead, which breaks if the server language changes.
    private static String violatedConstraint(DataIntegrityViolationException e) {
        Throwable cause = e;
        while (cause != null) {
            if (cause instanceof PSQLException psql && psql.getServerErrorMessage() != null) {
                return psql.getServerErrorMessage().getConstraint();
            }
            cause = cause.getCause();
        }
        return null;
    }

    public User getById(UUID id) {
        Optional<User> user = userRepository.findById(id);
        if (user.isEmpty()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "USER_NOT_FOUND", "User no longer exists");
        }
        return user.get();
    }

    // One statement, no lookup first: the row count says whether the user was still there.
    @Transactional
    public void deleteAccount(UUID id)
    {
        int deletedRows = userRepository.deleteUserById(id);
        if (deletedRows == 0) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "USER_NOT_FOUND", "User no longer exists");
        }
    }
}
