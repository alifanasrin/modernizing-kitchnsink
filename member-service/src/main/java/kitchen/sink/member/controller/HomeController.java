package kitchen.sink.member.controller;

import java.util.Map;
import kitchen.sink.member.config.OAuthClientProperties;
import kitchen.sink.member.dto.response.HomePage;
import kitchen.sink.member.service.HomePageService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Public pages: the welcome page (Login and Register start the OAuth flow) and the page shown after signing in. */
@Controller
public class HomeController {

    private static final Map<String, String> ERRORS = Map.of(
            "unreachable", "The sign-in service could not be reached. Please try again later.",
            "authorize_failed", "Sign-in could not be started. Please try again.",
            "invalid_client", "This application is not registered with the sign-in service.",
            "token_failed", "Sign-in could not be completed. Please try again.",
            "logout_failed", "An error occurred while logging you out.");

    private final OAuthClientProperties oauth;
    private final HomePageService homePageService;

    public HomeController(OAuthClientProperties oauth, HomePageService homePageService) {
        this.oauth = oauth;
        this.homePageService = homePageService;
    }

    /** Registration needs no OAuth: the browser goes straight to auth-service's hosted register page. */
    @GetMapping("/register")
    ResponseEntity<Void> register() {
        return ResponseEntity.status(HttpStatus.FOUND).header("Location", oauth.registerUrl()).build();
    }

    @GetMapping("/")
    String welcome(@RequestParam(name = "error", required = false) String error, Model model) {
        if (error != null) {
            model.addAttribute("error", ERRORS.getOrDefault(error, "Sign-in failed. Please try again."));
        }
        return "index";
    }

    /** The page after signing in (needs a valid token, see SecurityConfig); {@link HomePageService} decides what it shows. */
    @GetMapping("/home")
    String home(Authentication authentication, @RequestParam(name = "pageNo", defaultValue = "1") int pageNo,
                @RequestParam(name = "pageSize", defaultValue = "10") int pageSize, Model model) {
        HomePage page = homePageService.load(authentication.getName(),
                authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList(), pageNo, pageSize);
        model.addAttribute("memberName", page.memberName());
        if (page.members() != null) {
            model.addAttribute("pageSize", page.pageSize());
            model.addAttribute("members", page.members());
        }
        return "home";
    }
}
