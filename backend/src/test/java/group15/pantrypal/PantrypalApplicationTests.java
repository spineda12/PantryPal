package group15.pantrypal;

import group15.pantrypal.auth.UserAuthRepository;
import group15.pantrypal.auth.UserService;
import group15.pantrypal.useritems.UserItemsRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

@SpringBootTest
class PantrypalApplicationTests {

	// The whole backend starts with the test settings
	@Test
	void contextLoads() {
	}

	@Test
	void passwordMatchChecksTheHashedPassword() {
		String rawPassword = "mypassword";
		String encodedPassword = new BCryptPasswordEncoder().encode(rawPassword);

		UserService userService = new UserService(mock(UserAuthRepository.class), mock(UserItemsRepository.class));

		assertTrue(userService.passwordMatch(rawPassword, encodedPassword));
		assertFalse(userService.passwordMatch("wrongpassword", encodedPassword));
	}
}
