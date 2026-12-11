package group15.pantrypal;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// With the production setting server.forward-headers-strategy=framework, a request that
// reached Railway over HTTPS must send Google an https return address. Google rejects
// any address that doesn't exactly match the one registered in Google Cloud Console.
@SpringBootTest(properties = "server.forward-headers-strategy=framework")
class ForwardedHttpsTests extends ApiTestSupport {

    @Test
    void googleIsGivenTheHttpsReturnAddressBehindRailway() throws Exception {
        String location = mvc.perform(get("/oauth2/authorization/google")
                        .header("X-Forwarded-Proto", "https")
                        .header("X-Forwarded-Host", "pantrypal-api.up.railway.app")
                        .header("X-Forwarded-Port", "443"))
                .andExpect(status().is3xxRedirection())
                .andReturn().getResponse().getHeader("Location");

        assertThat(location).contains("redirect_uri=https://pantrypal-api.up.railway.app/login/oauth2/code/google");
    }
}
