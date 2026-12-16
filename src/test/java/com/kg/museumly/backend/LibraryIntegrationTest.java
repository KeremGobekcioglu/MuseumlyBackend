package com.kg.museumly.backend;

import com.kg.museumly.backend.security.google.GoogleTokenVerificationClient;
import com.kg.museumly.backend.security.jwt.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class LibraryIntegrationTest {

    private static final String LIBRARY = "/me/library";
    private static final String CHANGES = "/me/library/changes";

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private JwtService jwtService;

    // Same mock as the other full-app tests, so Spring reuses their context.
    @MockitoBean private GoogleTokenVerificationClient googleTokenVerificationClient;

    private UUID userId;
    private String token;

    // A fresh user per test, so tests never see each other's rows.
    @BeforeEach
    void newUser() {
        userId = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO users (id, google_sub, email, member_number) VALUES (?, ?, ?, ?)",
                userId, "lib-" + userId, "lib@example.com",
                ThreadLocalRandom.current().nextInt(10_000_000, 2_000_000_000));
        token = jwtService.issueToken(userId);
    }

    // A fresh Met work; a later call gets a higher id.
    private String work(String department, String status) {
        String sourceId = "lib-" + UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO artworks (source, source_id, department, status, title, image_small_url)
                VALUES ('met', ?, ?, ?, 'Test work', 'https://img/small.jpg')
                """, sourceId, department, status);
        return sourceId;
    }

    private String asianWork() {
        return work("Asian Art", "ACCEPTED");
    }

    private static String change(String kind, String op, String sourceId) {
        return """
                {"kind":"%s","op":"%s","source":"met","sourceId":"%s"}""".formatted(kind, op, sourceId);
    }

    private ResultActions push(String... changes) throws Exception {
        return mockMvc.perform(post(CHANGES)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"changes\":[" + String.join(",", changes) + "]}"));
    }

    private ResultActions pull() throws Exception {
        return mockMvc.perform(get(LIBRARY).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    @Test
    void emptyLibrary_isVersion0_andPrivate() throws Exception {
        pull().andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"0\""))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL,
                        allOf(containsString("no-store"), containsString("private"))))
                .andExpect(content().json("""
                        {"version":0,"favorites":[],"shares":[]}""", JsonCompareMode.STRICT));
    }

    @Test
    void pushThenPull_newestFirst_withServerSection() throws Exception {
        String asian = asianWork();
        String drawing = work("Drawings and Prints", "ACCEPTED"); // famous-only department; higher id
        // drawing first: if all rows got one time, the id tie-break would put drawing on top.
        push(change("favorite", "add", drawing), change("favorite", "add", asian), change("share", "add", asian))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(content().json("""
                        {"version":1,"rejected":[]}""", JsonCompareMode.STRICT));

        pull().andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"1\""))
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.favorites.length()").value(2))
                .andExpect(jsonPath("$.favorites[0].artwork.sourceId").value(asian))
                .andExpect(jsonPath("$.favorites[0].sectionId").value("asia"))
                .andExpect(jsonPath("$.favorites[0].at").isString())
                .andExpect(jsonPath("$.favorites[1].artwork.sourceId").value(drawing))
                .andExpect(jsonPath("$.favorites[1].sectionId").value("featured"))
                .andExpect(jsonPath("$.shares.length()").value(1))
                .andExpect(jsonPath("$.shares[0].artwork.sourceId").value(asian));
    }

    @Test
    void currentVersion_is304_alsoWhenMadeWeak() throws Exception {
        push(change("favorite", "add", asianWork())).andExpect(status().isOk());
        for (String etag : List.of("\"1\"", "W/\"1\"")) {
            mockMvc.perform(get(LIBRARY)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                            .header(HttpHeaders.IF_NONE_MATCH, etag))
                    .andExpect(status().isNotModified())
                    .andExpect(content().string(""));
        }
        mockMvc.perform(get(LIBRARY)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .header(HttpHeaders.IF_NONE_MATCH, "\"0\""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.favorites.length()").value(1));
    }

    @Test
    void badItems_areRejected_theRestIsWritten() throws Exception {
        String asian = asianWork();
        String rejectedWork = work("Asian Art", "REJECTED");
        push(change("share", "remove", asian),
                change("favorite", "add", "lib-no-such-work"),
                change("bogus", "add", asian),
                change("favorite", "add", rejectedWork),
                change("favorite", "add", asian))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rejected.length()").value(4))
                .andExpect(jsonPath("$.rejected[0].index").value(0))
                .andExpect(jsonPath("$.rejected[0].reason").value("SHARE_REMOVE_NOT_ALLOWED"))
                .andExpect(jsonPath("$.rejected[1].reason").value("ARTWORK_NOT_FOUND"))
                .andExpect(jsonPath("$.rejected[2].reason").value("UNKNOWN_KIND"))
                .andExpect(jsonPath("$.rejected[3].reason").value("ARTWORK_NOT_FOUND"))
                .andExpect(jsonPath("$.rejected[3].sourceId").value(rejectedWork));

        pull().andExpect(jsonPath("$.favorites.length()").value(1))
                .andExpect(jsonPath("$.favorites[0].artwork.sourceId").value(asian))
                .andExpect(jsonPath("$.shares.length()").value(0));
    }

    @Test
    void addThenRemoveInOneBatch_leavesNothing_andRemovingAgainIsHarmless() throws Exception {
        String asian = asianWork();
        push(change("favorite", "add", asian), change("favorite", "remove", asian), change("favorite", "remove", asian))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rejected.length()").value(0));
        pull().andExpect(jsonPath("$.favorites.length()").value(0));
    }

    @Test
    void reFavorite_movesTheWorkToTheTop() throws Exception {
        String first = asianWork();
        String second = asianWork();
        push(change("favorite", "add", first), change("favorite", "add", second)).andExpect(status().isOk());
        push(change("favorite", "add", first)).andExpect(status().isOk());
        pull().andExpect(jsonPath("$.version").value(2))
                .andExpect(jsonPath("$.favorites[0].artwork.sourceId").value(first))
                .andExpect(jsonPath("$.favorites[1].artwork.sourceId").value(second));
    }

    @Test
    void batchSize_mustBe1To100_andNothingIsWritten() throws Exception {
        push().andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_SIZE"));
        String[] tooMany = new String[101];
        Arrays.fill(tooMany, change("favorite", "add", asianWork()));
        push(tooMany).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_SIZE"));
        pull().andExpect(jsonPath("$.version").value(0));
    }

    @Test
    void deletedUser_rowsAreGone_andCallsAre401() throws Exception {
        String asian = asianWork();
        push(change("favorite", "add", asian), change("share", "add", asian)).andExpect(status().isOk());

        jdbcTemplate.update("DELETE FROM users WHERE id = ?", userId);
        Long left = jdbcTemplate.queryForObject(
                "SELECT (SELECT count(*) FROM favorites WHERE user_id = ?) + (SELECT count(*) FROM shares WHERE user_id = ?)",
                Long.class, userId, userId);
        assertEquals(0L, left);

        pull().andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
        push(change("favorite", "add", asian)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
    }

    @Test
    void noToken_is401() throws Exception {
        mockMvc.perform(get(LIBRARY)).andExpect(status().isUnauthorized());
    }
}