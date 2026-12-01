package kitchen.sink.member.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import kitchen.sink.member.dto.request.CreateMemberRequest;
import kitchen.sink.member.dto.request.MemberRequest;
import kitchen.sink.member.dto.response.MemberResponse;
import kitchen.sink.member.dto.response.PaginatedResponse;
import kitchen.sink.member.service.MemberService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/members")
public class MemberController {

    private static final Logger log = LoggerFactory.getLogger(MemberController.class);

    private final MemberService memberService;

    public MemberController(MemberService memberService) {
        this.memberService = memberService;
    }

    /** Returns a page of members sorted by name. Needs {@code profile:view} with scope any. */
    @PreAuthorize("hasAuthority('profile:view:any')")
    @GetMapping
    public ResponseEntity<PaginatedResponse<MemberResponse>> members(
            @RequestParam(name = "pageNo", defaultValue = "1") @Min(1) Integer pageNo,
            @RequestParam(name = "pageSize", defaultValue = "10") @Min(1) @Max(50) Integer pageSize) {
        log.debug("members page requested: pageNo={}, pageSize={}", pageNo, pageSize);
        return ResponseEntity.ok(memberService.getMembers(new MemberRequest(pageNo, pageSize)));
    }

    /**
     * Returns the caller's own member: the email is the {@code sub} claim of the access token
     * ({@link Principal#getName()}), never a request parameter. Needs {@code profile:view:self}, which {@code profile:view:any} also grants.
     */
    @PreAuthorize("hasAuthority('profile:view:self')")
    @GetMapping("/me")
    public ResponseEntity<MemberResponse> me(@AuthenticationPrincipal(expression = "subject") String email) {
        log.debug("own member requested");
        return ResponseEntity.ok(memberService.findByEmail(email));
    }

    /**
     * Creates the member that auth-service has just registered.
     *
     * <p>FUTURE SCOPE: restrict this API to service clients only. Introduce the concept of a service client
     * (a backend service with its own identity, as opposed to a user-facing app), issue it a token through the
     * OAuth 2 client-credentials grant, and require a dedicated permission (for example {@code members:create}) here.
     * Auth-service would be the only service client allowed to call it, so that no one can create a member without
     * going through registration.
     *
     * <p>UNTIL THEN: the endpoint is open in {@code SecurityConfig} because auth-service has no service-client token
     * yet. It must never be exposed publicly (no gateway or ingress route) and must only be reachable from the
     * internal network. Once service clients exist, remove the permitAll rule.
     */
    @PostMapping
    ResponseEntity<MemberResponse> createMember(@Valid @RequestBody CreateMemberRequest request) {
        log.debug("member creation requested");
        return ResponseEntity.status(HttpStatus.CREATED).body(memberService.createMember(request));
    }
}
