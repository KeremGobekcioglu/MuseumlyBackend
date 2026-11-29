package com.kg.museumly.backend;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.jayway.jsonpath.JsonPath;
import com.kg.museumly.backend.security.google.GoogleTokenVerificationClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public class AuthFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GoogleTokenVerificationClient googleClient;

    // Read from config so the range check follows application.yaml.
    @Value("${member-number.min}")
    private int memberNumberMin;

    @Value("${member-number.max}")
    private int memberNumberMax;

    @Test
    void googleLogin_thenMe_returnsTheSameUser() throws Exception {
        String googleSub = UUID.randomUUID().toString();
        stubGoogleToken("google-token-1", googleSub, "kerem@example.com");

        String accessToken = login("google-token-1");

        mockMvc.perform(get("/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("kerem@example.com"));
    }

    @Test
    void secondLogin_withSameGoogleAccount_returnsSameUser() throws Exception {
        String googleSub = UUID.randomUUID().toString();
        stubGoogleToken("google-token-a", googleSub, "same@example.com");
        stubGoogleToken("google-token-b", googleSub, "same@example.com");

        String firstId = meId(login("google-token-a"));
        String secondId = meId(login("google-token-b"));

        assertThat(secondId).isEqualTo(firstId);
    }

    @Test
    void googleLogin_withNameAndPicture_meReturnsProfileAndMemberNumberInRange() throws Exception {
        String googleSub = UUID.randomUUID().toString();
        stubGoogleToken("google-token-p", googleSub, "profile@example.com", "Ada Lovelace", "https://pic/ada.jpg");

        String me = meJson(login("google-token-p"));

        assertThat((String) JsonPath.read(me, "$.displayName")).isEqualTo("Ada Lovelace");
        assertThat((String) JsonPath.read(me, "$.pictureUrl")).isEqualTo("https://pic/ada.jpg");
        assertThat((Integer) JsonPath.read(me, "$.memberNumber")).isBetween(memberNumberMin, memberNumberMax);
    }

    @Test
    void secondLogin_withNewNameAndNoPicture_updatesProfileButKeepsIdAndMemberNumber() throws Exception {
        String googleSub = UUID.randomUUID().toString();
        stubGoogleToken("google-token-u1", googleSub, "update@example.com", "First Name", "https://pic/first.jpg");
        stubGoogleToken("google-token-u2", googleSub, "update@example.com", "Second Name", null);

        String first = meJson(login("google-token-u1"));
        String second = meJson(login("google-token-u2"));

        assertThat((String) JsonPath.read(second, "$.displayName")).isEqualTo("Second Name");
        assertThat((String) JsonPath.read(second, "$.pictureUrl")).isNull();
        assertThat((String) JsonPath.read(second, "$.id")).isEqualTo(JsonPath.read(first, "$.id"));
        assertThat((Integer) JsonPath.read(second, "$.memberNumber"))
                .isEqualTo(JsonPath.read(first, "$.memberNumber"));
    }

    @Test
    void googleLogin_withInvalidToken_returns401WithCode() throws Exception {
        when(googleClient.verify("bad-token")).thenReturn(null);

        mockMvc.perform(post("/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"bad-token\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_GOOGLE_TOKEN"));
    }

    @Test
    void me_withInvalidToken_returns401WithCode() throws Exception {
        mockMvc.perform(get("/me").header("Authorization", "Bearer not-a-real-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    private void stubGoogleToken(String idToken, String googleSub, String email) throws Exception {
        stubGoogleToken(idToken, googleSub, email, null, null);
    }

    // name and picture are optional Google claims: null leaves the claim out of the token.
    private void stubGoogleToken(String idToken, String googleSub, String email,
                                 String name, String picture) throws Exception {
        GoogleIdToken token = mock(GoogleIdToken.class);
        GoogleIdToken.Payload payload = new GoogleIdToken.Payload();
        payload.setSubject(googleSub);
        payload.setEmail(email);
        if (name != null) payload.set("name", name);
        if (picture != null) payload.set("picture", picture);
        when(token.getPayload()).thenReturn(payload);
        when(googleClient.verify(idToken)).thenReturn(token);
    }

    private String login(String idToken) throws Exception {
        MvcResult result = mockMvc.perform(post("/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"" + idToken + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }

    private String meId(String accessToken) throws Exception {
        return JsonPath.read(meJson(accessToken), "$.id");
    }

    private String meJson(String accessToken) throws Exception {
        MvcResult result = mockMvc.perform(get("/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andReturn();
        return result.getResponse().getContentAsString();
    }
}