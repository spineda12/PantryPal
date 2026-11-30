package group15.pantrypal;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.not;

// The shared list of foods: anyone logged in can add and read, nobody can change or delete.
class SharedFoodTests extends ApiTestSupport {

    @Test
    void canAddAndReadFoods() throws Exception {
        TestUser user = newUser();
        long food = newFood(user, "chicken", "meat");

        mvc.perform(get("/items/" + food).header("Authorization", user.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itemName").value("chicken"))
                .andExpect(jsonPath("$.itemCategory").value("meat"));
    }

    @Test
    void cannotChangeOrDeleteSharedFoods() throws Exception {
        TestUser owner = newUser();
        TestUser other = newUser();
        long food = newFood(owner, "bell peppers", "vegetable");

        for (TestUser user : new TestUser[] {owner, other}) {
            mvc.perform(put("/items/" + food)
                            .header("Authorization", user.bearer())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(toJson(Map.of("itemName", "hacked", "itemCategory", "x"))))
                    .andExpect(status().isMethodNotAllowed());
            mvc.perform(patch("/items/" + food)
                            .header("Authorization", user.bearer())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(toJson(Map.of("itemName", "hacked"))))
                    .andExpect(status().isMethodNotAllowed());
            mvc.perform(delete("/items/" + food).header("Authorization", user.bearer()))
                    .andExpect(status().isMethodNotAllowed());
        }

        mvc.perform(get("/items/" + food).header("Authorization", owner.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itemName").value("bell peppers"));
    }

    @Test
    void addingAFoodWithAnExistingIdCreatesANewFood() throws Exception {
        TestUser user = newUser();
        long original = newFood(user, "eggs", "dairy");

        mvc.perform(post("/items")
                        .header("Authorization", user.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("id", original, "itemName", "overwritten", "itemCategory", "other"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(not((int) original)));

        mvc.perform(get("/items/" + original).header("Authorization", user.bearer()))
                .andExpect(jsonPath("$.itemName").value("eggs"));
    }

    @Test
    void foodsNeedANameAndACategory() throws Exception {
        TestUser user = newUser();
        mvc.perform(post("/items")
                        .header("Authorization", user.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("itemName", "  ", "itemCategory", "other"))))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/items")
                        .header("Authorization", user.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("itemName", "straws"))))
                .andExpect(status().isBadRequest());
    }
}
