package group15.pantrypal;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.Map;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Each user can only see and change their own pantry.
class UserItemsSecurityTests extends ApiTestSupport {

    @Test
    void ownerCanSeeAndChangeTheirItems() throws Exception {
        TestUser alice = newUser();
        long food = newFood(alice, "rice", "grain");
        long item = addToPantry(alice, food, 2);

        mvc.perform(get("/userItems/user/" + alice.userId()).header("Authorization", alice.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(hasItem((int) item)));

        mvc.perform(patch("/userItems/" + item)
                        .header("Authorization", alice.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("quantity", 5, "isFavorite", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(5))
                .andExpect(jsonPath("$.isFavorite").value(true));
    }

    @Test
    void quantityNeverGoesBelowZero() throws Exception {
        TestUser alice = newUser();
        long item = addToPantry(alice, newFood(alice, "beans", "grain"), 1);

        mvc.perform(patch("/userItems/" + item)
                        .header("Authorization", alice.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("quantity", -3))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(0));
    }

    @Test
    void cannotListSomeoneElsesPantry() throws Exception {
        TestUser alice = newUser();
        TestUser bob = newUser();

        mvc.perform(get("/userItems/user/" + alice.userId()).header("Authorization", bob.bearer()))
                .andExpect(status().isForbidden());
    }

    @Test
    void cannotReadChangeOrDeleteSomeoneElsesItem() throws Exception {
        TestUser alice = newUser();
        TestUser bob = newUser();
        long item = addToPantry(alice, newFood(alice, "milk", "dairy"), 2);

        mvc.perform(get("/userItems/" + item).header("Authorization", bob.bearer()))
                .andExpect(status().isNotFound());
        mvc.perform(patch("/userItems/" + item)
                        .header("Authorization", bob.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("quantity", 99))))
                .andExpect(status().isNotFound());
        mvc.perform(put("/userItems/" + item)
                        .header("Authorization", bob.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("itemId", 1, "quantity", 99))))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/userItems/" + item).header("Authorization", bob.bearer()))
                .andExpect(status().isNotFound());

        // Alice's item is untouched
        mvc.perform(get("/userItems/" + item).header("Authorization", alice.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(2));
    }

    @Test
    void newItemsAlwaysGoInTheLoggedInUsersPantry() throws Exception {
        TestUser alice = newUser();
        TestUser bob = newUser();
        long food = newFood(bob, "eggs", "dairy");

        // Bob tries to put an item in Alice's pantry by sending her user id
        mvc.perform(post("/userItems")
                        .header("Authorization", bob.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("itemId", food, "userId", alice.userId(), "quantity", 1))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value((int) bob.userId()));

        mvc.perform(get("/userItems").header("Authorization", alice.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].itemId").value(not(hasItem((int) food))));
    }

    @Test
    void cannotMoveAnItemToSomeoneElsesPantry() throws Exception {
        TestUser alice = newUser();
        TestUser bob = newUser();
        long item = addToPantry(bob, newFood(bob, "flour", "grain"), 1);

        // PATCH ignores a userId in the body
        mvc.perform(patch("/userItems/" + item)
                        .header("Authorization", bob.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("userId", alice.userId()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value((int) bob.userId()));
    }
}
