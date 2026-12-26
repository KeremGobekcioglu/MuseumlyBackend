package com.kg.museumly.backend.dtos;

import jakarta.validation.constraints.NotBlank;

// The refresh token says which login to end. No access token needed: it may have expired already.
public record LogoutRequest(
        @NotBlank String refreshToken
) {
}
