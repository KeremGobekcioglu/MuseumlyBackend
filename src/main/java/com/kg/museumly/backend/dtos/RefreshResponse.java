package com.kg.museumly.backend.dtos;

import java.time.Instant;

public record RefreshResponse(
        String accessToken,
        String refreshToken,
        Instant refreshExpiresAt // serialized as an ISO-8601 UTC string
) {
}
