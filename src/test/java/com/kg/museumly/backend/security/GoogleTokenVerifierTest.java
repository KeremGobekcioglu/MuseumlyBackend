package com.kg.museumly.backend.security;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.kg.museumly.backend.exception.ApiException;
import com.kg.museumly.backend.security.google.GoogleAuthConfig;
import com.kg.museumly.backend.security.google.GoogleTokenVerificationClient;
import com.kg.museumly.backend.security.google.GoogleTokenVerifier;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GoogleTokenVerifierTest {

    @Test
    void verify_throwsApiException_whenTokenIsInvalid() throws Exception
    {
        GoogleTokenVerificationClient client = mock(GoogleTokenVerificationClient.class);
        when(client.verify("bad-token")).thenReturn(null);

        GoogleTokenVerifier googleTokenVerifier = new GoogleTokenVerifier(client);

        assertThatThrownBy(() -> googleTokenVerifier.verify("bad-token"))
                .isInstanceOf(ApiException.class)
                .hasMessage("Invalid Google ID token");
    }

    @Test
    void verify_throwsApiException_whenVerificationFails() throws Exception {
        GoogleTokenVerificationClient client = mock(GoogleTokenVerificationClient.class);
        when(client.verify("any-token")).thenThrow(new GeneralSecurityException("boom"));

        GoogleTokenVerifier tokenVerifier = new GoogleTokenVerifier(client);

        assertThatThrownBy(() -> tokenVerifier.verify("any-token"))
                .isInstanceOf(ApiException.class)
                .hasMessage("Could not verify Google ID token");
    }

    @Test
    void verify_returnsPayload_whenTokenIsValid() throws Exception {
        GoogleTokenVerificationClient client = mock(GoogleTokenVerificationClient.class);
        GoogleIdToken mockToken = mock(GoogleIdToken.class);
        GoogleIdToken.Payload payload = new GoogleIdToken.Payload();
        payload.setSubject("some-google-sub");

        when(client.verify("good-token")).thenReturn(mockToken);
        when(mockToken.getPayload()).thenReturn(payload);

        GoogleTokenVerifier tokenVerifier = new GoogleTokenVerifier(client);

        assertThat(tokenVerifier.verify("good-token").getSubject()).isEqualTo("some-google-sub");
    }

    // Real Google verifier, no mock: these tokens are rejected before the signature check, so no network.
    @Test
    void verify_withRealGoogleVerifier_rejectsMalformedTokens() {
        GoogleAuthConfig config = new GoogleAuthConfig();
        GoogleTokenVerifier verifier = new GoogleTokenVerifier(
                config.googleTokenVerificationClient(config.googleIdTokenVerifier("test-client")));

        String noExpiry = base64Url("{\"alg\":\"RS256\"}") + "."
                + base64Url("{\"iss\":\"accounts.google.com\",\"aud\":\"test-client\"}") + ".AAAA";

        for (String token : List.of("not-a-token", "fake.token.value", noExpiry)) {
            assertThatThrownBy(() -> verifier.verify(token))
                    .as(token)
                    .isInstanceOf(ApiException.class)
                    .hasFieldOrPropertyWithValue("status", HttpStatus.UNAUTHORIZED);
        }
    }

    private static String base64Url(String json) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }
}
