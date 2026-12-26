package com.kg.museumly.backend;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.jayway.jsonpath.JsonPath;
import com.kg.museumly.backend.security.google.GoogleTokenVerificationClient;
import com.kg.museumly.backend.service.SessionCleanup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class RefreshTokenIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SessionCleanup sessionCleanup;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private GoogleTokenVerificationClient googleClient;

    @MockitoBean
    private Clock clock;

    // Whole seconds: Postgres rounds nanoseconds, which would blur the exact deadline.
    private final Instant start = Instant.now().truncatedTo(ChronoUnit.SECONDS);

    @BeforeEach
    void startClock() {
        when(clock.instant()).thenReturn(start);
    }

    @Test
    void reusedToken_closesItsSessionButNotTheOtherDevice() throws Exception {
        String googleSub = UUID.randomUUID().toString();
        String phone1 = loginRefreshToken(googleSub);
        String tablet = loginRefreshToken(googleSub);
        String phone2 = refreshOk(phone1);

        assertRejected(phone1);  // reuse
        assertRejected(phone2);  // fails if the revocation was rolled back
        refreshOk(tablet);
    }

    @Test
    void everyRefreshStartsANew30Days() throws Exception {
        String first = loginRefreshToken(UUID.randomUUID().toString());
        when(clock.instant()).thenReturn(start.plus(29, ChronoUnit.DAYS));
        String second = refreshOk(first);
        when(clock.instant()).thenReturn(start.plus(58, ChronoUnit.DAYS));
        String third = refreshOk(second);
        when(clock.instant()).thenReturn(start.plus(88, ChronoUnit.DAYS)); // exactly 30 days unused
        assertRejected(third);
    }

    @Test
    void sameTokenAtTheSameTime_onlyOneWins() throws Exception {
        String token = loginRefreshToken(UUID.randomUUID().toString());
        CountDownLatch go = new CountDownLatch(1);
        Callable<Integer> call = () -> {
            go.await();
            return refresh(token).getStatus();
        };
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<Integer> a = pool.submit(call);
            Future<Integer> b = pool.submit(call);
            go.countDown();
            assertThat(List.of(a.get(), b.get())).containsExactlyInAnyOrder(200, 401);
        }
    }

    private String loginRefreshToken(String googleSub) throws Exception {
        String idToken = UUID.randomUUID().toString();
        stubGoogleToken(idToken, googleSub, "r@example.com");
        return JsonPath.read(loginJson(idToken), "$.refreshToken");
    }

    private MockHttpServletResponse refresh(String token) throws Exception {
        return mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + token + "\"}"))
                .andReturn().getResponse();
    }

    private String refreshOk(String token) throws Exception {
        MockHttpServletResponse response = refresh(token);
        assertThat(response.getStatus()).isEqualTo(200);
        return JsonPath.read(response.getContentAsString(), "$.refreshToken");
    }

    private void assertRejected(String token) throws Exception {
        MockHttpServletResponse response = refresh(token);
        assertThat(response.getStatus()).isEqualTo(401);
        assertThat((String) JsonPath.read(response.getContentAsString(), "$.code"))
                .isEqualTo("INVALID_REFRESH_TOKEN");
    }

    private void stubGoogleToken(String idToken, String googleSub, String email) throws Exception {
        GoogleIdToken token = mock(GoogleIdToken.class);
        GoogleIdToken.Payload payload = new GoogleIdToken.Payload();
        payload.setSubject(googleSub);
        payload.setEmail(email);
        when(token.getPayload()).thenReturn(payload);
        when(googleClient.verify(idToken)).thenReturn(token);
    }

    private String loginJson(String idToken) throws Exception {
        MvcResult result = mockMvc.perform(post("/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"" + idToken + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return result.getResponse().getContentAsString();
    }

    @Test
    void logout_endsThisLoginButNotTheOtherDevice() throws Exception {
        String googleSub = UUID.randomUUID().toString();
        String phone = loginRefreshToken(googleSub);
        String tablet = loginRefreshToken(googleSub);

        logout(phone);

        assertRejected(phone);
        refreshOk(tablet);
    }

    // The app can send the old token when a refresh finished just before the logout.
    @Test
    void logout_withAnAlreadySwappedToken_endsTheNewOneToo() throws Exception {
        String first = loginRefreshToken(UUID.randomUUID().toString());
        String second = refreshOk(first);

        logout(first);

        assertRejected(second);
    }

    @Test
    void logout_withUnknownOrEndedToken_isStill204() throws Exception {
        String token = loginRefreshToken(UUID.randomUUID().toString());
        logout("unknown-token");
        logout(token);
        logout(token);
    }

    @Test
    void cleanup_deletesASignedOutSession_butKeepsUsedTokensOfALiveOne() throws Exception {
        String signedOut = loginRefreshToken(UUID.randomUUID().toString());
        logout(signedOut);
        String used = loginRefreshToken(UUID.randomUUID().toString());
        String live = refreshOk(used);

        sessionCleanup.deleteEndedSessions();

        assertThat(rowCount(signedOut)).isZero();
        assertRejected(used);
        // Rejected only because the used row survived and its reuse closed the session.
        assertRejected(live);
    }

    @Test
    void cleanup_deletesASessionUnusedFor30Days() throws Exception {
        String token = loginRefreshToken(UUID.randomUUID().toString());
        when(clock.instant()).thenReturn(start.plus(30, ChronoUnit.DAYS));

        sessionCleanup.deleteEndedSessions();

        assertThat(rowCount(token)).isZero();
    }

    // The table stores hashes, so Postgres hashes the token the same way.
    private int rowCount(String token) {
        return jdbcTemplate.queryForObject(
                "SELECT count(*) FROM refresh_tokens WHERE token_hash = encode(sha256(convert_to(?, 'UTF8')), 'hex')",
                Integer.class, token);
    }

    // Every logout must answer 204, so the check lives here.
    private void logout(String token) throws Exception {
        mockMvc.perform(post("/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + token + "\"}"))
                .andExpect(status().isNoContent());
    }
}
