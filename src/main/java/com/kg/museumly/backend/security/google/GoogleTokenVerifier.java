package com.kg.museumly.backend.security.google;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.kg.museumly.backend.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.security.GeneralSecurityException;

public class GoogleTokenVerifier {

    private static final Logger log = LoggerFactory.getLogger(GoogleTokenVerifier.class);

    private final GoogleTokenVerificationClient client;

    public GoogleTokenVerifier(GoogleTokenVerificationClient client) {
        this.client = client;
    }

    public GoogleIdToken.Payload verify(String idTokenString)
    {
        GoogleIdToken idToken;
        try {
            idToken = client.verify(idTokenString);
        }
        // The library throws unchecked exceptions for malformed tokens (IllegalArgumentException,
        // NullPointerException), so anything thrown by this one call means "not verified".
        catch (GeneralSecurityException | IOException | RuntimeException e)
        {
            // Class name only: the message can contain parts of the token.
            log.warn("Google ID token verification failed: {}", e.getClass().getSimpleName());
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_GOOGLE_TOKEN",
                    "Could not verify Google ID token");
        }

        if(idToken == null)
        {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_GOOGLE_TOKEN",
                    "Invalid Google ID token");
        }
        return idToken.getPayload();
    }
}
