package group15.pantrypal.config;

import group15.pantrypal.auth.LoginCodeService;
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

// Runs right after Google says "this person signed in". The backend doesn't keep
// sessions, so this is the only moment we still know who it is: we find or create
// their account and send the browser back to the app's /oauthcallback page with a
// one-time code. The page trades the code for a login token (POST
// /api/auth/google/exchange), so the token itself never appears in an address.
@Component
public class Oauth2LoginSuccessHandler implements AuthenticationSuccessHandler {

    private final UserService userService;
    private final LoginCodeService loginCodes;
    private final String frontendUrl;

    public Oauth2LoginSuccessHandler(UserService userService,
                                     LoginCodeService loginCodes,
                                     @Value("${app.frontend-url}") String frontendUrl) {
        this.userService = userService;
        this.loginCodes = loginCodes;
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
            response.sendRedirect(frontendUrl + "/login?error=google");
            return;
        }

        // Our account for that email (found, or created the first time)
        UserAuth user = userService.createOrUpdateOAuth2User(email, name);

        // Back to the app with only a one-time code (letters, digits, - and _, so it's
        // safe in an address as-is)
        response.sendRedirect(frontendUrl + "/oauthcallback?code=" + loginCodes.createCode(user.getUserId()));
    }
}
