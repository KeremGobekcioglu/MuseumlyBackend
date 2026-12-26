package com.kg.museumly.backend.controller;

import com.kg.museumly.backend.dtos.*;
import com.kg.museumly.backend.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }


    // /auth/google
    @PostMapping("/google")
    public AuthResponse loginWithGoogle(@Valid @RequestBody GoogleLoginRequest request)
    {
        LoginResult result = authService.loginWithGoogle(request.idToken());
        return new AuthResponse(
                result.accessToken(),
                result.refreshToken(),
                result.refreshExpiresAt(),
                result.googleSub()
        );
    }

    @PostMapping("/refresh")
    public RefreshResponse refresh(
            @Valid @RequestBody RefreshRequest request
    )
    {
        return authService.refresh(request.refreshToken());
    }

    // Always 204 for a non-blank token. The user wanted to leave and has left,
    // so an unknown or already ended token is not an error.
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody LogoutRequest request)
    {
        authService.logout(request.refreshToken());
    }

}
