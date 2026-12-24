package com.kg.museumly.backend.dtos;

import java.time.Instant;

// What a successful Google login produces. The controller turns it into AuthResponse.
public record LoginResult(String accessToken, String refreshToken, Instant refreshExpiresAt, String googleSub) {
}