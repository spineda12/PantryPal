package group15.pantrypal.auth;

import group15.pantrypal.useritems.UserItemsRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.util.Optional;

@Service
public class UserService {

    private final UserAuthRepository userAuthRepository;
    private final UserItemsRepository userItemsRepository;
    private final BCryptPasswordEncoder passwordEncoder;

    public UserService(UserAuthRepository userAuthRepository, UserItemsRepository userItemsRepository) {
        this.userAuthRepository = userAuthRepository;
        this.userItemsRepository = userItemsRepository;
        this.passwordEncoder = new BCryptPasswordEncoder();
    }

    // Create a user for manual registration
    public void createUser(String name, String username, String password, String role) {
        validateUserInput(username, password);

        if (findByUsername(username).isPresent()) {
            throw new ValidationException("User already exists.");
        }

        UserAuth userAuth = new UserAuth();
        userAuth.setName(name);
        userAuth.setUsername(username);
        userAuth.setPassword(passwordEncoder.encode(password)); // Encrypt password
        userAuth.setRole(role); // Set role
        userAuth.setEmail(null); // Email not needed for manual registration

        userAuthRepository.save(userAuth);
    }

    // Overloaded createUser method for default role = "USER"
    public void createUser(String name, String username, String password) {
        createUser(name, username, password, "USER");
    }

    // Create or update a user for OAuth2 login
    public UserAuth createOrUpdateOAuth2User(String email, String name) {
        // Check if user already exists
        Optional<UserAuth> existingUser = findByEmail(email);

        UserAuth userAuth;
        if (existingUser.isEmpty()) {
            // Create a new user
            userAuth = new UserAuth();
            userAuth.setName(name);
            userAuth.setUsername(email);
            userAuth.setEmail(email);
            userAuth.setRole("USER"); // Default to "USER" role for OAuth2 users
            userAuth.setPassword(null); // password not needed for OAuth2 users
        } else {
            userAuth = existingUser.get();
            userAuth.setName(existingUser.get().getName()); // Update the name if needed
        }
        return saveUser(userAuth);
    }

    private Optional<UserAuth> findByEmail(String email) {
        return userAuthRepository.findByEmail(email);
    }

    // Save user to the database
    public UserAuth saveUser(UserAuth userAuth) {
        if (userAuth == null) {
            throw new IllegalArgumentException("User must not be null");
        }
        return userAuthRepository.save(userAuth);
    }

    // Validate user input
    private void validateUserInput(String username, String password) {
        if (username == null || password == null) {
            throw new ValidationException("Username and password must not be null");
        }
    }

    // Find a user by username
    public Optional<UserAuth> findByUsername(String username) {
        return userAuthRepository.findByUsername(username);
    }

    // Delete a user by object
    // Deletes the account and everything in its pantry, all or nothing.
    // The shared foods (chicken, eggs...) stay, since other pantries use them.
    @Transactional
    public void deleteUser(UserAuth userAuth) {
        if (userAuth == null) {
            throw new IllegalArgumentException("User must not be null");
        }
        userItemsRepository.deleteByUserId(userAuth.getUserId());
        userAuthRepository.delete(userAuth);
    }

    // Delete a user by ID
    @Transactional
    public void deleteUserById(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID must not be null");
        }
        userItemsRepository.deleteByUserId(userId);
        userAuthRepository.deleteById(userId);
    }

    public boolean passwordMatch(String rawPassword, String encodedPassword) {
        return passwordEncoder.matches(rawPassword, encodedPassword);
    }

    public Optional<UserAuth> findById(Long userId) {
        return userAuthRepository.findById(userId);
    }

    // The name to show in the app: the person's name, or their username
    // for older accounts that don't have one
    public static String displayName(UserAuth user) {
        String name = user.getName();
        return (name == null || name.isBlank()) ? user.getUsername() : name.trim();
    }

    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public static class ValidationException extends RuntimeException {
        public ValidationException(String message) {
            super(message);
        }
    }
}
