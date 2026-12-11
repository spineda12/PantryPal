package group15.pantrypal.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.web.servlet.config.annotation.CorsRegistration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.net.URI;

import static org.springframework.security.config.Customizer.withDefaults;

@Configuration
@EnableWebSecurity
public class AppConfig implements WebMvcConfigurer {

    private static final Logger log = LoggerFactory.getLogger(AppConfig.class);

    private final String frontendUrl;
    private final boolean production;

    public AppConfig(@Value("${app.frontend-url}") String frontendUrl,
                     @Value("${app.production:false}") boolean production) {
        this.frontendUrl = frontendUrl;
        this.production = production;
        if (production) {
            URI origin = URI.create(frontendUrl);
            if (!"https".equals(origin.getScheme()) || origin.getHost() == null
                    || origin.getRawUserInfo() != null || !origin.getRawPath().isEmpty()
                    || origin.getRawQuery() != null || origin.getRawFragment() != null) {
                throw new IllegalStateException("FRONTEND_URL must be an HTTPS origin without a trailing slash");
            }
        }
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        CorsRegistration cors = registry.addMapping("/**")
                .allowedOrigins(frontendUrl)
                .allowedMethods("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true);
        if (!production) {
            cors.allowedOriginPatterns("http://localhost:*", "http://127.0.0.1:*");
        }
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   Oauth2LoginSuccessHandler googleLoginSuccess,
                                                   ObjectProvider<ClientRegistrationRepository> registrations) throws Exception {
        boolean googleEnabled = registrations.getIfAvailable() != null;
        http
                // Sign up, log in, Google login and /hello are public. Everything else needs
                // "Authorization: Bearer <token>" from /api/auth/login or Google login.
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers("/api/auth/register", "/api/auth/login", "/hello", "/", "/error").permitAll();
                    if (googleEnabled) {
                        auth.requestMatchers("/oauth2/authorization/google", "/login/oauth2/code/google",
                                "/api/auth/google/exchange").permitAll();
                    }
                    auth.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                            .anyRequest().authenticated();
                })
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .oauth2ResourceServer(oauth -> oauth.jwt(withDefaults()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .cors(withDefaults())
                .csrf(AbstractHttpConfigurer::disable);
        if (googleEnabled) {
            http.oauth2Login(oauth2 -> oauth2
                    .successHandler(googleLoginSuccess)
                    .failureHandler((request, response, exception) -> {
                        log.warn("Google login failed: {}", exception.getMessage());
                        response.sendRedirect(frontendUrl + "/logIn?error=google");
                    }));
        }
        return http.build();
    }
}
