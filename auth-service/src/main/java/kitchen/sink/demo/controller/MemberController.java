package kitchen.sink.demo.controller;

import jakarta.validation.Valid;
import kitchen.sink.demo.dto.request.RegistrationRequest;
import kitchen.sink.demo.dto.response.RegistrationResponse;
import kitchen.sink.demo.enumeration.Scope;
import kitchen.sink.demo.service.MemberService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Member endpoints. {@code POST /member/register} is public (no token). {@code POST /member/deactivate/{email}} needs
 * a token: {@code @PreAuthorize} lets in the {@code account:deactivate} permission group, and this controller tells the
 * scopes apart (only a token with scope {@code any} may deactivate someone else's account).
 */
@RestController
@RequestMapping("/member")
public class MemberController {

    private static final Logger log = LoggerFactory.getLogger(MemberController.class);

    private static final String DEACTIVATE_ANY = "account:deactivate:" + Scope.ANY.claim();

    private final MemberService memberService;

    public MemberController(MemberService memberService) {
        this.memberService = memberService;
    }

    /** Registers a new member (200 with a message, or 409/500/503 if the member could not be created). */
    @PostMapping("/register")
    ResponseEntity<RegistrationResponse> register(@Valid @RequestBody RegistrationRequest request) {
        log.debug("registration request received");
        return ResponseEntity.ok(memberService.registerUser(request));
    }
//todo:: fix this
    @PreAuthorize("hasAuthority('account:deactivate:self')")
    @PostMapping("/deactivate/{email}")
    public ResponseEntity<Void> deactivate(@PathVariable String email, Authentication authentication) {
        boolean anyScope = authentication.getAuthorities().stream()
                .anyMatch(authority -> DEACTIVATE_ANY.equals(authority.getAuthority()));
        memberService.deactivate(email, authentication.getName(), anyScope);
        return ResponseEntity.noContent().build();
    }
}
