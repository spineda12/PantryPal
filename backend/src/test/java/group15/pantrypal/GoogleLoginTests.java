package group15.pantrypal;

import group15.pantrypal.auth.UserAuth;
import group15.pantrypal.auth.UserAuthRepository;
import group15.pantrypal.config.Oauth2LoginSuccessHandler;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Google login. These never contact Google: the first test only checks where we send
// the browser, and the others call our success handler as if Google had said "yes",
// then trade the one-time code for a token like the app does.
class GoogleLoginTests extends ApiTestSupport {

    @Autowired
    Oauth2LoginSuccessHandler successHandler;

    @Autowired
    UserAuthRepository users;

    @Test
    void startingGoogleLoginSendsTheBrowserToGoogle() throws Exception {
        String location = mvc.perform(get("/oauth2/authorization/google"))
                .andExpect(status().is3xxRedirection())
                .andReturn().getResponse().getHeader("Location");

        assertThat(location).startsWith("https://accounts.google.com/");
        assertThat(location).contains("client_id=test-client-id");
        assertThat(location).contains("scope=openid%20profile%20email");
        assertThat(location).contains("redirect_uri=http://localhost/login/oauth2/code/google");
    }

    @Test
    void googleLoginCreatesTheAccountAndSendsTheAppAWorkingToken() throws Exception {
        Map<String, String> params = googleSignsIn("ada@example.com", "Ada Lovelace");

        UserAuth saved = users.findByEmail("ada@example.com").orElseThrow();
        assertThat(saved.getUsername()).isEqualTo("ada@example.com");
        assertThat(saved.getName()).isEqualTo("Ada Lovelace");
        assertThat(params.get("userId")).isEqualTo(String.valueOf(saved.getUserId()));
        assertThat(params.get("username")).isEqualTo("ada@example.com");
        assertThat(params.get("name")).isEqualTo("Ada Lovelace");

        // The token works like a normal login token
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + params.get("token")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ada Lovelace"));
    }

    @Test
    void signingInWithGoogleAgainUsesTheSameAccount() throws Exception {
        String first = googleSignsIn("same@example.com", "Same Person").get("userId");
        String second = googleSignsIn("same@example.com", "Same Person").get("userId");

        assertThat(second).isEqualTo(first);
    }

    @Test
    void theAddressHasOnlyAOneTimeCodeNeverTheLoginToken() throws Exception {
        String redirect = googleSaysYes("private@example.com", "Private Person");

        Map<String, String> params = UriComponentsBuilder.fromUriString(redirect).build()
                .getQueryParams().toSingleValueMap();
        assertThat(params).containsOnlyKeys("code");
        assertThat(params.get("code")).matches("[A-Za-z0-9_-]{43}");
    }

    @Test
    void aCodeWorksOnlyOnce() throws Exception {
        String code = codeFromRedirect(googleSaysYes("once@example.com", "Once"));

        exchange(code).andExpect(status().isOk());
        exchange(code).andExpect(status().isUnauthorized());
    }

    @Test
    void aMadeUpCodeDoesNotWork() throws Exception {
        exchange("not-a-real-code").andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/google/exchange")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void googleLoginWithoutAnEmailGoesBackToTheLoginPage() throws Exception {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("sub", "12345");
        attributes.put("name", "No Email");
        MockHttpServletResponse response = callSuccessHandler(attributes);

        assertThat(response.getRedirectedUrl()).isEqualTo("http://localhost:8081/logIn?error=google");
    }

    // Pretends Google signed this person in and the app finished the login like
    // oauthCallback.jsx does; returns what the exchange sent back
    private Map<String, String> googleSignsIn(String email, String name) throws Exception {
        String code = codeFromRedirect(googleSaysYes(email, name));
        JsonNode body = json.readTree(exchange(code)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        Map<String, String> result = new HashMap<>();
        body.fields().forEachRemaining(field -> result.put(field.getKey(), field.getValue().asText()));
        return result;
    }

    // Where our backend sends the browser after Google says this person signed in
    private String googleSaysYes(String email, String name) throws Exception {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("sub", "google-id-" + email);
        attributes.put("email", email);
        attributes.put("name", name);
        return callSuccessHandler(attributes).getRedirectedUrl();
    }

    private String codeFromRedirect(String redirect) {
        assertThat(redirect).startsWith("http://localhost:8081/oauthCallback?code=");
        return UriComponentsBuilder.fromUriString(redirect).build().getQueryParams().getFirst("code");
    }

    private ResultActions exchange(String code) throws Exception {
        return mvc.perform(post("/api/auth/google/exchange")
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(Map.of("code", code))));
    }

    private MockHttpServletResponse callSuccessHandler(Map<String, Object> attributes) throws Exception {
        DefaultOAuth2User googleUser = new DefaultOAuth2User(AuthorityUtils.createAuthorityList("ROLE_USER"), attributes, "sub");
        MockHttpServletResponse response = new MockHttpServletResponse();
        successHandler.onAuthenticationSuccess(new MockHttpServletRequest(), response,
                new TestingAuthenticationToken(googleUser, null));
        return response;
    }
}
