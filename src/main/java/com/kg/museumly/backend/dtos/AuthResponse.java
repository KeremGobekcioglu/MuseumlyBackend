package com.kg.museumly.backend.dtos;

import java.time.Instant;

public record AuthResponse(
        String accessToken,
        String refreshToken,
        Instant refreshExpiresAt, // serialized as an ISO-8601 UTC string
        String googleSub          // login only; the app matches deletion reminders with it (phase 02)
) {
}
