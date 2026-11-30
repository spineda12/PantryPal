package group15.pantrypal.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import static org.springframework.security.config.Customizer.withDefaults;

@Configuration
@EnableWebSecurity
public class AppConfig implements WebMvcConfigurer {

    private static final Logger log = LoggerFactory.getLogger(AppConfig.class);

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        // Expo web runs on localhost:8081 (or 19006 on older Expo versions).
        // Phones running Expo Go don't use CORS, so they work regardless.
        registry.addMapping("/**")
                .allowedOriginPatterns("http://localhost:*", "http://127.0.0.1:*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   Oauth2LoginSuccessHandler googleLoginSuccess,
                                                   @Value("${app.frontend-url}") String frontendUrl) throws Exception {
        http
                // Sign up, log in, Google login and /hello are public. Everything else needs
                // "Authorization: Bearer <token>" from /api/auth/login or Google login.
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/register", "/api/auth/login", "/hello", "/", "/error").permitAll()
                        // Google login: /oauth2/authorization/google starts it,
                        // /login/oauth2/code/google is where Google sends the user back
                        .requestMatchers("/oauth2/**", "/login/**").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll() // Allow preflight requests
                        .anyRequest().authenticated()
                )
                // Google login (client ID and secret come from GOOGLE_CLIENT_ID / GOOGLE_CLIENT_SECRET).
                // On success, Oauth2LoginSuccessHandler sends the browser back to the app with our token.
                .oauth2Login(oauth2 -> oauth2
                        .successHandler(googleLoginSuccess)
                        .failureHandler((request, response, exception) -> {
                            log.warn("Google login failed: {}", exception.getMessage());
                            response.sendRedirect(frontendUrl + "/logIn?error=google");
                        })
                )
                // Without this, turning on Google login makes Spring answer requests
                // that have no token with a redirect to Google. The app needs a plain 401
                // so authFetch can send the user to the login screen.
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .oauth2ResourceServer(oauth -> oauth.jwt(withDefaults()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .cors(withDefaults())
                .csrf(AbstractHttpConfigurer::disable);
        return http.build();
    }
}
