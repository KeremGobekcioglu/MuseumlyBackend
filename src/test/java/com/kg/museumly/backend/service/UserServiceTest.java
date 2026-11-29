package com.kg.museumly.backend.service;

import com.kg.museumly.backend.entity.User;
import com.kg.museumly.backend.exception.ApiException;
import com.kg.museumly.backend.repository.UserRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// Tests: findOrCreateByGoogleSub's branches (profile update, member-number retry, concurrent signup, other errors).
// Extend: build the DB error with violation("<constraint>") and stub saveAndFlush to throw it.
public class UserServiceTest {

    private static final String SUB = "google-sub-1";

    private final UserRepository repository = mock(UserRepository.class);
    private final UserService service = new UserService(repository, 100, 999, 10);

    @Test
    public void existingUserGetsGoogleProfileIncludingNullPicture() {
        User stored = user(SUB, 123, "Old Name", "https://old/pic.jpg");
        when(repository.findByGoogleSub(SUB)).thenReturn(Optional.of(stored));
        when(repository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User result = service.findOrCreateByGoogleSub(SUB, "a@example.com", "New Name", null);

        assertEquals("New Name", result.getDisplayName());
        assertNull(result.getPictureUrl());
        verify(repository).save(stored);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    public void memberNumberClashRetriesWithANumberInRange() {
        when(repository.findByGoogleSub(SUB)).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any(User.class)))
                .thenThrow(violation("users_member_number_key"))
                .thenAnswer(inv -> inv.getArgument(0));

        User result = service.findOrCreateByGoogleSub(SUB, "a@example.com", "Name", null);

        ArgumentCaptor<User> tried = ArgumentCaptor.forClass(User.class);
        verify(repository, times(2)).saveAndFlush(tried.capture());
        assertSame(tried.getAllValues().get(1), result);
        for (User attempt : tried.getAllValues()) {
            assertTrue(attempt.getMemberNumber() >= 100 && attempt.getMemberNumber() <= 999,
                    "member number out of range: " + attempt.getMemberNumber());
        }
    }

    @Test
    public void concurrentSignupOfSameUserReturnsTheExistingRowWithoutRetry() {
        User createdMeanwhile = user(SUB, 456, "Name", null);
        when(repository.findByGoogleSub(SUB))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(createdMeanwhile));
        when(repository.saveAndFlush(any(User.class))).thenThrow(violation("users_google_sub_key"));

        User result = service.findOrCreateByGoogleSub(SUB, "a@example.com", "Name", null);

        assertSame(createdMeanwhile, result);
        verify(repository, times(1)).saveAndFlush(any());
    }

    @Test
    public void violationWithoutConstraintNameIsRethrownWithoutRetry() {
        DataIntegrityViolationException notNull = violation(null);
        when(repository.findByGoogleSub(SUB)).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any(User.class))).thenThrow(notNull);

        DataIntegrityViolationException thrown = assertThrows(DataIntegrityViolationException.class,
                () -> service.findOrCreateByGoogleSub(SUB, null, "Name", null));

        assertSame(notNull, thrown);
        verify(repository, times(1)).saveAndFlush(any());
    }

    @Test
    public void everyAttemptClashingEndsWithMemberNumberUnavailableAfterMaxAttempts() {
        when(repository.findByGoogleSub(SUB)).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any(User.class))).thenThrow(violation("users_member_number_key"));

        ApiException thrown = assertThrows(ApiException.class,
                () -> service.findOrCreateByGoogleSub(SUB, "a@example.com", "Name", null));

        assertEquals("MEMBER_NUMBER_UNAVAILABLE", thrown.getCode());
        verify(repository, times(10)).saveAndFlush(any());
    }

    // Same nesting as production: Spring wraps Hibernate's exception, which wraps the driver's.
    // ServerErrorMessage parses Postgres wire fields: one letter code + value, NUL-separated ('n' = constraint).
    private static DataIntegrityViolationException violation(String constraint) {
        String fields = "SERROR\0C23505\0Mduplicate key value\0" + (constraint == null ? "" : "n" + constraint + "\0");
        PSQLException driverError = new PSQLException(new ServerErrorMessage(fields));
        ConstraintViolationException hibernateError =
                new ConstraintViolationException("could not execute statement", driverError, null);
        return new DataIntegrityViolationException("could not execute statement", hibernateError);
    }

    private static User user(String googleSub, int memberNumber, String displayName, String pictureUrl) {
        return new User(UUID.randomUUID(), googleSub, "a@example.com", memberNumber,
                displayName, pictureUrl, Instant.now());
    }
}
