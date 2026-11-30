package group15.pantrypal;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Shared helpers for the API tests: start the backend (with the test database),
// sign up and log in test users, and add foods and pantry items.
@SpringBootTest
@AutoConfigureMockMvc
abstract class ApiTestSupport {

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected ObjectMapper json;

    // Every test user gets a new username, so tests never collide
    private static final AtomicInteger counter = new AtomicInteger();

    // A logged-in test user
    protected record TestUser(String token, long userId, String username) {
        String bearer() {
            return "Bearer " + token;
        }
    }

    protected TestUser newUser() throws Exception {
        return newUser("Test Person");
    }

    protected TestUser newUser(String name) throws Exception {
        String username = "testuser" + counter.incrementAndGet();
        String password = "password-" + username;
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("name", name, "username", username, "password", password))))
                .andExpect(status().isOk());
        JsonNode login = login(username, password);
        return new TestUser(login.get("token").asText(), login.get("userId").asLong(), username);
    }

    protected JsonNode login(String username, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("username", username, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return json.readTree(result.getResponse().getContentAsString());
    }

    // Adds a food to the shared list; returns its id
    protected long newFood(TestUser user, String name, String category) throws Exception {
        MvcResult result = mvc.perform(post("/items")
                        .header("Authorization", user.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("itemName", name, "itemCategory", category))))
                .andExpect(status().isCreated())
                .andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    // Puts a food in the user's pantry; returns the pantry item's id
    protected long addToPantry(TestUser user, long foodId, int quantity) throws Exception {
        MvcResult result = mvc.perform(post("/userItems")
                        .header("Authorization", user.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("itemId", foodId, "quantity", quantity))))
                .andExpect(status().isCreated())
                .andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    protected String toJson(Object value) throws Exception {
        return json.writeValueAsString(value);
    }
}
