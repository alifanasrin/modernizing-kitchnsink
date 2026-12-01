package kitchen.sink.member.controller;

import static org.assertj.core.api.Assertions.assertThat;

import kitchen.sink.member.config.OAuthClientProperties;
import kitchen.sink.member.service.HomePageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;

@ExtendWith(MockitoExtension.class)
class HomeControllerTest {

    @Mock
    HomePageService homePageService;

    final OAuthClientProperties properties = new OAuthClientProperties("client", "http://localhost:8081/oauth/callback",
            "http://auth/oauth2/authorize", "http://auth/oauth2/token", "http://auth/register", "http://auth/auth/logout");

    HomeController controller() {
        return new HomeController(properties, homePageService);
    }

    @Test
    void welcome_withoutAnError_rendersTheIndexPageWithoutANotice() {
        Model model = new ExtendedModelMap();

        assertThat(controller().welcome(null, model)).isEqualTo("index");
        assertThat(model.containsAttribute("error")).isFalse();
    }

    @Test
    void welcome_withAKnownErrorCode_showsItsMessage() {
        Model model = new ExtendedModelMap();

        assertThat(controller().welcome("unreachable", model)).isEqualTo("index");
        assertThat(model.getAttribute("error"))
                .isEqualTo("The sign-in service could not be reached. Please try again later.");
    }

    @Test
    void welcome_showsAMessageForEveryCodeTheOAuthFlowCanProduce() {
        for (String code : new String[] {"unreachable", "authorize_failed", "invalid_client", "token_failed", "logout_failed"}) {
            Model model = new ExtendedModelMap();
            controller().welcome(code, model);
            assertThat((String) model.getAttribute("error")).as(code).isNotBlank()
                    .isNotEqualTo("Sign-in failed. Please try again.");
        }
    }

    @Test
    void welcome_withAnUnknownErrorCode_fallsBackToAGenericMessage_andNeverEchoesTheCode() {
        Model model = new ExtendedModelMap();

        controller().welcome("<script>alert(1)</script>", model);

        assertThat(model.getAttribute("error")).isEqualTo("Sign-in failed. Please try again.");
    }

    @Test
    void register_redirectsToTheHostedRegisterPage() {
        var response = controller().register();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FOUND);
        assertThat(response.getHeaders().getFirst("Location")).isEqualTo("http://auth/register");
    }
}
