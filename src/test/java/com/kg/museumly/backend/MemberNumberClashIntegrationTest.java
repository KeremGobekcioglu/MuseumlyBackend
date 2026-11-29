package com.kg.museumly.backend;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.kg.museumly.backend.security.google.GoogleTokenVerificationClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Tests: a real Postgres UNIQUE error on member_number is recognised as a clash and retried.
// A one-number range that is already taken must end in MEMBER_NUMBER_UNAVAILABLE; INTERNAL_ERROR would mean
// the driver's constraint name was not read. Own class: the range override must not reach other tests.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@TestPropertySource(properties = {"member-number.min=7", "member-number.max=7"})
class MemberNumberClashIntegrationTest {

    private final String takenSub = "clash-taken-" + UUID.randomUUID();
    private final String newSub = "clash-new-" + UUID.randomUUID();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private GoogleTokenVerificationClient googleClient;

    @AfterEach
    void deleteCreatedUsers() {
        jdbcTemplate.update("DELETE FROM users WHERE google_sub IN (?, ?)", takenSub, newSub);
    }

    @Test
    void signup_whenOnlyMemberNumberIsTaken_returnsMemberNumberUnavailable() throws Exception {
        jdbcTemplate.update("INSERT INTO users (google_sub, email, member_number) VALUES (?, 'taken@example.com', 7)",
                takenSub);
        stubGoogle("clash-token", newSub, "new@example.com");

        mockMvc.perform(post("/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"clash-token\"}"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("MEMBER_NUMBER_UNAVAILABLE"));
    }

    private void stubGoogle(String idToken, String sub, String email) throws Exception {
        GoogleIdToken token = mock(GoogleIdToken.class);
        GoogleIdToken.Payload payload = new GoogleIdToken.Payload();
        payload.setSubject(sub);
        payload.setEmail(email);
        when(token.getPayload()).thenReturn(payload);
        when(googleClient.verify(idToken)).thenReturn(token);
    }
}
