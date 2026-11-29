package kitchen.sink.member.controller;

import java.util.Map;
import kitchen.sink.member.config.OAuthClientProperties;
import kitchen.sink.member.dto.request.MemberRequest;
import kitchen.sink.member.dto.response.MemberResponse;
import kitchen.sink.member.exception.MemberNotFoundException;
import kitchen.sink.member.service.MemberService;
import org.springframework.security.core.Authentication;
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
            "token_failed", "Sign-in could not be completed. Please try again.");

    private static final String VIEW_ALL_MEMBERS = "profile:view:any";
    private static final int PAGE_SIZE = 10;

    private final OAuthClientProperties oauth;
    private final MemberService memberService;

    public HomeController(OAuthClientProperties oauth, MemberService memberService) {
        this.oauth = oauth;
        this.memberService = memberService;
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

    /**
     * The page after signing in (needs a valid token, see SecurityConfig). Only a token with
     * {@code profile:view:any}, the same authority {@code GET /members} needs, gets the member list; for anyone else
     * the section is not rendered at all.
     */
    @GetMapping("/home")
    String home(Authentication authentication, @RequestParam(name = "pageNo", defaultValue = "1") int pageNo,
                Model model) {
        if (authentication.getAuthorities().stream().anyMatch(a -> VIEW_ALL_MEMBERS.equalsIgnoreCase(a.getAuthority()))) {
            model.addAttribute("members", memberService.getMembers(new MemberRequest(Math.max(1, pageNo), PAGE_SIZE)));
        }
        // greet the user by name; the token's sub is their email. No member record (or no name): plain heading.
        try {
            model.addAttribute("memberName", fullName(memberService.findByEmail(authentication.getName())));
        } catch (MemberNotFoundException e) {
            // nothing to show
        }
        return "home";
    }
    private static String fullName(MemberResponse member) {
        if (member == null) {
            return null;
        }
        String last = member.lastName() == null ? "" : member.lastName().trim();
        return (member.firstName() + " " + last).trim();
    }
}
