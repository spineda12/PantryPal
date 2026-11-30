package group15.pantrypal.config;

import group15.pantrypal.auth.TokenService;
import group15.pantrypal.auth.UserAuth;
import group15.pantrypal.auth.UserService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

// Runs right after Google says "this person signed in". The backend doesn't keep
// sessions, so this is the only moment we still know who it is: we find or create
// their account, make our own login token, and send the browser back to the app's
// /oauthCallback page, which saves the token just like a normal login.
@Component
public class Oauth2LoginSuccessHandler implements AuthenticationSuccessHandler {

    private final UserService userService;
    private final TokenService tokenService;
    private final String frontendUrl;

    public Oauth2LoginSuccessHandler(UserService userService,
                                     TokenService tokenService,
                                     @Value("${app.frontend-url}") String frontendUrl) {
        this.userService = userService;
        this.tokenService = tokenService;
        this.frontendUrl = frontendUrl;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException, ServletException {
        // Who Google says signed in
        OAuth2User googleUser = (OAuth2User) authentication.getPrincipal();
        String email = googleUser.getAttribute("email");
        String name = googleUser.getAttribute("name");

        if (email == null) {
            // Without an email we can't match or create an account
            response.sendRedirect(frontendUrl + "/logIn?error=google");
            return;
        }

        // Our account for that email (found, or created the first time),
        // so the token carries our database's user id
        UserAuth user = userService.createOrUpdateOAuth2User(email, name);
        String token = tokenService.createToken(user);

        // Back to the app with the login details; encoded so special characters
        // in the token or email can't break the address
        response.sendRedirect(frontendUrl + "/oauthCallback"
                + "?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8)
                + "&userId=" + user.getUserId()
                + "&username=" + URLEncoder.encode(user.getUsername(), StandardCharsets.UTF_8)
                + "&name=" + URLEncoder.encode(UserService.displayName(user), StandardCharsets.UTF_8));
    }
}
