package group15.pantrypal.auth;

import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

// One-time codes for finishing Google login.
// After Google says "yes", the backend sends the browser back to the app with a short
// random code in the address instead of the real login token. Addresses end up in
// browser history and server logs, so what's in them must be useless to anyone else:
// each code works once, only for a minute, and the app trades it for the token with a
// private POST request (see UserAuthController#exchangeGoogleCode).
//
// Codes are kept in memory, which is fine for one backend instance. If the backend ever
// runs as several copies, move these to the database or a shared cache.
@Service
public class LoginCodeService {

    static final Duration LIFETIME = Duration.ofSeconds(60);

    private record Pending(long userId, Instant expiresAt) {}

    private final Map<String, Pending> codes = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final Clock clock;

    public LoginCodeService() {
        this(Clock.systemUTC());
    }

    LoginCodeService(Clock clock) {
        this.clock = clock;
    }

    // A new code for this user
    public String createCode(long userId) {
        Instant now = clock.instant();
        codes.values().removeIf(p -> !p.expiresAt().isAfter(now)); // forget old, unused codes
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        codes.put(code, new Pending(userId, now.plus(LIFETIME)));
        return code;
    }

    // The user id for a code, if the code is real and not expired. Using a code deletes it.
    public Optional<Long> redeem(String code) {
        if (code == null) {
            return Optional.empty();
        }
        Pending pending = codes.remove(code);
        if (pending == null || !pending.expiresAt().isAfter(clock.instant())) {
            return Optional.empty();
        }
        return Optional.of(pending.userId());
    }
}
