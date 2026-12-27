package com.kg.museumly.backend;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.jayway.jsonpath.JsonPath;
import com.kg.museumly.backend.security.google.GoogleTokenVerificationClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

// DELETE /me through the real endpoints. Requests commit, so every test signs up its own users.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AccountDeletionIntegrationTest {

    // Table -> the column that holds the user's id.
    private static final Map<String, String> USER_TABLES = Map.of(
            "users", "id", "favorites", "user_id", "shares", "user_id", "refresh_tokens", "user_id");

    private record Login(String accessToken, String refreshToken) {}

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private DataSource dataSource;
    @Autowired private JwtEncoder jwtEncoder;

    // Same mock as the other full-app tests, so Spring reuses their context.
    @MockitoBean private GoogleTokenVerificationClient googleClient;

    @Test
    void deletesEverythingOfThisUser_andNothingOfTheOther() throws Exception {
        String subA = UUID.randomUUID().toString();
        Login phoneA = login(subA);
        Login tabletA = login(subA);
        Login loginB = login(UUID.randomUUID().toString());
        UUID a = userId(phoneA);
        UUID b = userId(loginB);
        fillLibrary(phoneA);
        fillLibrary(loginB);
        assertRowCounts(a, 1, 2, 1, 2);
        assertRowCounts(b, 1, 2, 1, 1);
        Map<String, List<String>> rowsOfB = rows(b);

        assertDeleted(deleteMe(phoneA));

        assertNoRows(a);
        assertThat(rows(b)).isEqualTo(rowsOfB);
        assertError(refresh(phoneA.refreshToken()), "INVALID_REFRESH_TOKEN");
        assertError(refresh(tabletA.refreshToken()), "INVALID_REFRESH_TOKEN");
        assertThat(refresh(loginB.refreshToken()).getStatus()).isEqualTo(200);
    }

    @Test
    void secondDelete_is401UserNotFound() throws Exception {
        Login login = login(UUID.randomUUID().toString());

        assertDeleted(deleteMe(login));

        assertError(deleteMe(login), "USER_NOT_FOUND");
    }

    @Test
    void missingOrExpiredToken_is401_andDeletesNothing() throws Exception {
        Login login = login(UUID.randomUUID().toString());
        UUID id = userId(login);
        fillLibrary(login);
        Map<String, List<String>> before = rows(id);
        Map<String, Long> totalsBefore = totalRows();

        assertError(send(delete("/me")), "UNAUTHORIZED");
        assertError(send(withToken(delete("/me"), expiredToken(id))), "UNAUTHORIZED");

        assertThat(rows(id)).isEqualTo(before);
        assertThat(totalRows()).isEqualTo(totalsBefore);
    }

    @Test
    void signingInAgain_startsANewAccount_thatTheOldTokenCannotTouch() throws Exception {
        String sub = UUID.randomUUID().toString();
        Login old = login(sub);
        UUID oldId = userId(old);
        fillLibrary(old);
        assertDeleted(deleteMe(old));

        Login fresh = login(sub);
        UUID newId = userId(fresh);
        assertThat(newId).isNotEqualTo(oldId);
        assertLibraryIsEmpty(fresh);
        Map<String, List<String>> before = rows(newId);

        assertError(send(withToken(get("/me"), old.accessToken())), "USER_NOT_FOUND");
        assertError(send(withToken(get("/me/library"), old.accessToken())), "USER_NOT_FOUND");
        assertError(push(old, change("favorite", acceptedWork())), "USER_NOT_FOUND");
        assertError(deleteMe(old), "USER_NOT_FOUND");

        assertNoRows(oldId);
        assertThat(rows(newId)).isEqualTo(before);
        assertThat(userId(fresh)).isEqualTo(newId);
        assertLibraryIsEmpty(fresh);
    }

    @Test
    void pushThenDelete_atTheSameTime() throws Exception {
        Login login = login(UUID.randomUUID().toString());
        UUID id = userId(login);
        fillLibrary(login);
        String work = acceptedWork();

        List<MockHttpServletResponse> responses = runInOrder(id,
                () -> push(login, change("favorite", work), change("share", work)), "update users",
                () -> deleteMe(login), "delete from users");

        assertThat(responses.get(0).getStatus()).isEqualTo(200);
        assertThat((List<?>) JsonPath.read(responses.get(0).getContentAsString(), "$.rejected")).isEmpty();
        assertDeleted(responses.get(1));
        assertNoRows(id);
    }

    @Test
    void deleteThenPush_atTheSameTime() throws Exception {
        Login login = login(UUID.randomUUID().toString());
        UUID id = userId(login);
        fillLibrary(login);
        String work = acceptedWork();

        List<MockHttpServletResponse> responses = runInOrder(id,
                () -> deleteMe(login), "delete from users",
                () -> push(login, change("favorite", work), change("share", work)), "update users");

        assertDeleted(responses.get(0));
        assertError(responses.get(1), "USER_NOT_FOUND");
        assertNoRows(id);
    }

    // Holds the user row until both requests queue on it: first behind us, second behind the first.
    // Postgres then lets them through in that order.
    private List<MockHttpServletResponse> runInOrder(
            UUID userId,
            Callable<MockHttpServletResponse> first, String firstSql,
            Callable<MockHttpServletResponse> second, String secondSql) throws Exception {
        // The connection closes before the pool, so a failed wait can't leave the requests stuck.
        try (ExecutorService pool = Executors.newFixedThreadPool(2);
             Connection holder = dataSource.getConnection()) {
            holder.setAutoCommit(false);
            try {
                int holderPid = lockUser(holder, userId);
                Future<MockHttpServletResponse> a = pool.submit(first);
                int firstPid = awaitBlockedBy(holderPid, firstSql, a);
                Future<MockHttpServletResponse> b = pool.submit(second);
                awaitBlockedBy(firstPid, secondSql, b);
                holder.commit();
                return List.of(a.get(30, TimeUnit.SECONDS), b.get(30, TimeUnit.SECONDS));
            } finally {
                holder.rollback(); // no-op after the commit
            }
        }
    }

    private static int lockUser(Connection connection, UUID userId) throws Exception {
        try (PreparedStatement lock = connection.prepareStatement(
                "SELECT pg_backend_pid() FROM users WHERE id = ? FOR UPDATE")) {
            lock.setObject(1, userId);
            try (ResultSet rs = lock.executeQuery()) {
                assertThat(rs.next()).as("user row to lock").isTrue();
                return rs.getInt(1);
            }
        }
    }

    // Returns the pid of the connection that runs this SQL and waits for blockerPid.
    private int awaitBlockedBy(int blockerPid, String sqlStart, Future<?> request) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (System.nanoTime() < deadline) {
            List<Integer> pids = jdbcTemplate.queryForList("""
                    SELECT pid FROM pg_stat_activity
                    WHERE ? = ANY (pg_blocking_pids(pid)) AND lower(query) LIKE ? || '%'
                    """, Integer.class, blockerPid, sqlStart);
            if (!pids.isEmpty()) {
                return pids.getFirst();
            }
            assertThat(request.isDone()).as("request finished without waiting for the lock").isFalse();
            Thread.sleep(20);
        }
        throw new AssertionError("No '" + sqlStart + "' waiting for pid " + blockerPid);
    }

    private Login login(String googleSub) throws Exception {
        String idToken = UUID.randomUUID().toString();
        GoogleIdToken token = mock(GoogleIdToken.class);
        GoogleIdToken.Payload payload = new GoogleIdToken.Payload();
        payload.setSubject(googleSub);
        payload.setEmail("delete@example.com");
        when(token.getPayload()).thenReturn(payload);
        when(googleClient.verify(idToken)).thenReturn(token);

        MockHttpServletResponse response = send(post("/auth/google")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"idToken\":\"" + idToken + "\"}"));
        assertThat(response.getStatus()).isEqualTo(200);
        String json = response.getContentAsString();
        return new Login(JsonPath.read(json, "$.accessToken"), JsonPath.read(json, "$.refreshToken"));
    }

    private UUID userId(Login login) throws Exception {
        MockHttpServletResponse response = send(withToken(get("/me"), login.accessToken()));
        assertThat(response.getStatus()).isEqualTo(200);
        return UUID.fromString(JsonPath.read(response.getContentAsString(), "$.id"));
    }

    private MockHttpServletResponse deleteMe(Login login) throws Exception {
        return send(withToken(delete("/me"), login.accessToken()));
    }

    private MockHttpServletResponse refresh(String refreshToken) throws Exception {
        return send(post("/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + refreshToken + "\"}"));
    }

    private MockHttpServletResponse push(Login login, String... changes) throws Exception {
        return send(withToken(post("/me/library/changes"), login.accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"changes\":[" + String.join(",", changes) + "]}"));
    }

    // Two favorites and one share.
    private void fillLibrary(Login login) throws Exception {
        String work = acceptedWork();
        MockHttpServletResponse response = push(login,
                change("favorite", work), change("favorite", acceptedWork()), change("share", work));
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat((List<?>) JsonPath.read(response.getContentAsString(), "$.rejected")).isEmpty();
    }

    private static String change(String kind, String sourceId) {
        return """
                {"kind":"%s","op":"add","source":"met","sourceId":"%s"}""".formatted(kind, sourceId);
    }

    private String acceptedWork() {
        String sourceId = "del-" + UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO artworks (source, source_id, department, status, title, image_small_url)
                VALUES ('met', ?, 'Asian Art', 'ACCEPTED', 'Test work', 'https://img/small.jpg')
                """, sourceId);
        return sourceId;
    }

    // Correctly signed and for a real user: only the expiry is wrong.
    private String expiredToken(UUID userId) {
        Instant expiresAt = Instant.now().minusSeconds(3600);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("museumly-backend")
                .subject(userId.toString())
                .issuedAt(expiresAt.minusSeconds(3600))
                .expiresAt(expiresAt)
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    private static MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private MockHttpServletResponse send(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request).andReturn().getResponse();
    }

    private static void assertDeleted(MockHttpServletResponse response) throws Exception {
        assertThat(response.getStatus()).isEqualTo(204);
        assertThat(response.getContentAsString()).isEmpty();
    }

    private static void assertError(MockHttpServletResponse response, String code) throws Exception {
        assertThat(response.getStatus()).isEqualTo(401);
        assertThat((String) JsonPath.read(response.getContentAsString(), "$.code")).isEqualTo(code);
    }

    private void assertLibraryIsEmpty(Login login) throws Exception {
        MockHttpServletResponse response = send(withToken(get("/me/library"), login.accessToken()));
        assertThat(response.getStatus()).isEqualTo(200);
        String json = response.getContentAsString();
        assertThat((Integer) JsonPath.read(json, "$.version")).isZero();
        assertThat((List<?>) JsonPath.read(json, "$.favorites")).isEmpty();
        assertThat((List<?>) JsonPath.read(json, "$.shares")).isEmpty();
    }

    private void assertNoRows(UUID userId) {
        assertRowCounts(userId, 0, 0, 0, 0);
    }

    private void assertRowCounts(UUID userId, int users, int favorites, int shares, int refreshTokens) {
        Map<String, List<String>> rows = rows(userId);
        assertThat(rows.get("users")).hasSize(users);
        assertThat(rows.get("favorites")).hasSize(favorites);
        assertThat(rows.get("shares")).hasSize(shares);
        assertThat(rows.get("refresh_tokens")).hasSize(refreshTokens);
    }

    // Whole rows as text, so a changed column shows up too, not only a missing row.
    private Map<String, List<String>> rows(UUID userId) {
        Map<String, List<String>> rows = new LinkedHashMap<>();
        USER_TABLES.forEach((table, idColumn) -> rows.put(table, jdbcTemplate.queryForList(
                "SELECT to_jsonb(t)::text FROM " + table + " t WHERE t." + idColumn + " = ? ORDER BY 1",
                String.class, userId)));
        return rows;
    }

    private Map<String, Long> totalRows() {
        Map<String, Long> totals = new LinkedHashMap<>();
        USER_TABLES.keySet().forEach(table -> totals.put(table,
                jdbcTemplate.queryForObject("SELECT count(*) FROM " + table, Long.class)));
        return totals;
    }
}
