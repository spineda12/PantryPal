package group15.pantrypal;

import group15.pantrypal.auth.UserAuthRepository;
import group15.pantrypal.useritems.UserItemsRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Deleting an account removes its pantry, but not the shared foods or anyone else's pantry.
class AccountDeletionTests extends ApiTestSupport {

    @Autowired
    UserAuthRepository users;

    @Autowired
    UserItemsRepository userItems;

    @Autowired
    ItemRepository foods;

    @Test
    void deletingAnAccountRemovesItsPantryItems() throws Exception {
        TestUser leaving = newUser();
        TestUser staying = newUser();
        long food = newFood(leaving, "pasta", "grain");
        addToPantry(leaving, food, 2);
        addToPantry(leaving, newFood(leaving, "tomatoes", "vegetable"), 3);
        addToPantry(staying, food, 1);

        mvc.perform(delete("/api/auth/users/account").header("Authorization", leaving.bearer()))
                .andExpect(status().isOk());

        assertThat(users.findById(leaving.userId())).isEmpty();
        assertThat(userItems.findByUserId(leaving.userId())).isEmpty();
        // Other people's pantries and the shared foods stay
        assertThat(userItems.findByUserId(staying.userId())).hasSize(1);
        assertThat(foods.findById(food)).isPresent();
    }
}
