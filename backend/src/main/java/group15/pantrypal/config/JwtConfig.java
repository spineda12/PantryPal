package group15.pantrypal.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

// Signs login tokens (encoder) and checks them on every request (decoder),
// both with the same secret from JWT_SECRET.
@Configuration
public class JwtConfig {

    @Value("${app.jwt-secret}")
    private String secret;

    @Value("${app.production:false}")
    private boolean production;

    private SecretKey secretKey() {
        if (production && (secret.equals("dev-only-secret-change-me-dev-only-secret-change-me")
                || secret.equals("change-me-to-a-long-random-string-at-least-32-chars"))) {
            throw new IllegalStateException("JWT_SECRET must be unique in production");
        }
        if (secret.isBlank() || secret.length() < 32) {
            throw new IllegalStateException("app.jwt-secret (JWT_SECRET) must be at least 32 characters long");
        }
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder() {
        return new NimbusJwtEncoder(new ImmutableSecret<>(secretKey()));
    }

    @Bean
    public JwtDecoder jwtDecoder() {
        return NimbusJwtDecoder.withSecretKey(secretKey()).macAlgorithm(MacAlgorithm.HS256).build();
    }
}
