package group15.pantrypal;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Sign up, log in, and the rule that everything else needs a valid token.
class AuthApiTests extends ApiTestSupport {

    @Test
    void loginReturnsTokenUserIdUsernameAndName() throws Exception {
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("name", "Ada Lovelace", "username", "ada-login", "password", "secret-pass"))))
                .andExpect(status().isOk());

        JsonNode login = login("ada-login", "secret-pass");

        assertThat(login.get("token").asText()).isNotBlank();
        assertThat(login.get("userId").asLong()).isPositive();
        assertThat(login.get("username").asText()).isEqualTo("ada-login");
        assertThat(login.get("name").asText()).isEqualTo("Ada Lovelace");
    }

    @Test
    void accountWithoutANameShowsItsUsername() throws Exception {
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("name", "", "username", "no-name-user", "password", "secret-pass"))))
                .andExpect(status().isOk());

        assertThat(login("no-name-user", "secret-pass").get("name").asText()).isEqualTo("no-name-user");
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        TestUser user = newUser();
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("username", user.username(), "password", "wrong-password"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unknownUsernameIsRejected() throws Exception {
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("username", "nobody-here", "password", "whatever"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void usernameCanOnlyBeUsedOnce() throws Exception {
        TestUser user = newUser();
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("name", "Copy", "username", user.username(), "password", "another-pass"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void requestsWithoutATokenGet401() throws Exception {
        for (String path : new String[] {"/userItems", "/items", "/items/1", "/api/auth/me"}) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void browserRequestsWithoutATokenGet401NotARedirectToGoogle() throws Exception {
        // With Google login on, Spring's default would be to redirect browsers to Google.
        // The app needs a plain 401 so it can show its own login screen.
        mvc.perform(get("/userItems").accept(MediaType.TEXT_HTML))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void fakeTokenGets401() throws Exception {
        mvc.perform(get("/userItems").header("Authorization", "Bearer not.a.real-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void helloIsPublic() throws Exception {
        mvc.perform(get("/hello")).andExpect(status().isOk());
    }

    @Test
    void meReturnsTheProfileButNeverThePassword() throws Exception {
        TestUser user = newUser("Grace Hopper");
        mvc.perform(get("/api/auth/me").header("Authorization", user.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(user.username()))
                .andExpect(jsonPath("$.name").value("Grace Hopper"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }
}
