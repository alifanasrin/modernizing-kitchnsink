package kitchen.sink.member.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.time.LocalDateTime;
import kitchen.sink.member.dto.response.ErrorResponse;
import kitchen.sink.member.dto.response.TokenResponse;
import kitchen.sink.member.exception.OAuthClientException;
import kitchen.sink.member.service.OAuthClientService;
import kitchen.sink.member.service.OAuthClientService.Authorization;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Login through auth-service: this service is the OAuth client (authorization code + PKCE). The
 * browser never sees auth-service's authorize call; it only follows the 302s from here.
 * <ol>
 * <li>{@code /oauth/login}: authorize, keep verifier and state in cookies, go to the hosted login page</li>
 * <li>{@code /oauth/callback}: auth-service sends the browser back with {@code code}; swap it for tokens</li>
 * <li>{@code POST /oauth/logout}: revoke the session at auth-service and clear the cookies</li>
 * </ol>
 */
@Controller
@RequestMapping("/oauth")
public class OAuthController {

    private static final Logger log = LoggerFactory.getLogger(OAuthController.class);
    private static final String VERIFIER_COOKIE = "oauth-verifier";
    private static final String STATE_COOKIE = "oauth-state";
    private static final String ACCESS_COOKIE = "access-token";
    private static final String REFRESH_COOKIE = "refresh-token";
    private static final String FLOW_PATH = "/oauth";
    private static final Duration FLOW_TTL = Duration.ofMinutes(10);
    private static final Duration REFRESH_TTL = Duration.ofDays(7);

    private final OAuthClientService oauth;

    public OAuthController(OAuthClientService oauth) {
        this.oauth = oauth;
    }

    @GetMapping("/login")
    ResponseEntity<Void> login(HttpServletRequest http) {
        return begin(http);
    }

    @GetMapping("/callback")
    ResponseEntity<Void> callback(@RequestParam(name = "code", required = false) String code,
                                  @RequestParam(name = "state", required = false) String state,
                                  @CookieValue(name = VERIFIER_COOKIE, required = false) String verifier,
                                  @CookieValue(name = STATE_COOKIE, required = false) String sentState,
                                  HttpServletRequest http) {
        if (code == null || verifier == null || sentState == null || !sentState.equals(state)) {
            log.warn("oauth callback refused: missing code, verifier or matching state");
            return failure("token_failed", http);
        }
        try {
            TokenResponse tokens = oauth.exchange(code, verifier);
            log.info("login: session established");
            ResponseEntity.BodyBuilder out = ResponseEntity.status(HttpStatus.FOUND).header(HttpHeaders.LOCATION, "/home")
                    .cacheControl(CacheControl.noStore());
            out.header(HttpHeaders.SET_COOKIE, cookie(ACCESS_COOKIE, tokens.accessToken(), "/",
                    Duration.ofSeconds(tokens.expiresIn() > 0 ? tokens.expiresIn() : 900), http).toString());
            if (tokens.refreshToken() != null) {
                out.header(HttpHeaders.SET_COOKIE, cookie(REFRESH_COOKIE, tokens.refreshToken(), "/", REFRESH_TTL, http).toString());
            }
            // the flow is over: code, verifier and state are single use
            out.header(HttpHeaders.SET_COOKIE, cookie(VERIFIER_COOKIE, "", FLOW_PATH, Duration.ZERO, http).toString());
            out.header(HttpHeaders.SET_COOKIE, cookie(STATE_COOKIE, "", FLOW_PATH, Duration.ZERO, http).toString());
            return out.build();
        } catch (OAuthClientException e) {
            log.warn("oauth callback failed: {}", e.getMessage());
            return failure(e.getReason(), http);
        }
    }

    /**
     * Ends the session: revokes it at auth-service, then clears the token cookies. POST only, so a link or image on
     * another site cannot log the user out (SameSite=Lax keeps the cookies off cross-site POSTs). If auth-service does
     * not revoke the session the cookies are kept (the user is still signed in) and a 502 error body is returned,
     * with no redirect, so the user can try again.
     */
    @PostMapping("/logout")
    ResponseEntity<?> logout(@CookieValue(name = ACCESS_COOKIE) String accessToken,
                             HttpServletRequest http) {
        try {
            oauth.logout(accessToken);
        } catch (OAuthClientException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).cacheControl(CacheControl.noStore())
                    .body(new ErrorResponse(HttpStatus.BAD_GATEWAY.value(),
                            "An error occurred while logging you out.", LocalDateTime.now()));
        }
        return ResponseEntity.status(HttpStatus.SEE_OTHER).header(HttpHeaders.LOCATION, "/")
                .header(HttpHeaders.SET_COOKIE, cookie(ACCESS_COOKIE, "", "/", Duration.ZERO, http).toString())
                .header(HttpHeaders.SET_COOKIE, cookie(REFRESH_COOKIE, "", "/", Duration.ZERO, http).toString())
                .cacheControl(CacheControl.noStore()).build();
    }

    private ResponseEntity<Void> begin(HttpServletRequest http) {
        try {
            Authorization start = oauth.start();
            return ResponseEntity.status(HttpStatus.FOUND).header(HttpHeaders.LOCATION, start.loginPageUrl())
                    .header(HttpHeaders.SET_COOKIE, cookie(VERIFIER_COOKIE, start.verifier(), FLOW_PATH, FLOW_TTL, http).toString())
                    .header(HttpHeaders.SET_COOKIE, cookie(STATE_COOKIE, start.state(), FLOW_PATH, FLOW_TTL, http).toString())
                    .cacheControl(CacheControl.noStore()).build();
        } catch (OAuthClientException e) {
            log.error("oauth start failed: {}", e.getMessage());
            return failure(e.getReason(), http);
        }
    }

    private static ResponseEntity<Void> failure(String reason, HttpServletRequest http) {
        return ResponseEntity.status(HttpStatus.FOUND).header(HttpHeaders.LOCATION, "/?error=" + reason)
                .header(HttpHeaders.SET_COOKIE, cookie(VERIFIER_COOKIE, "", FLOW_PATH, Duration.ZERO, http).toString())
                .header(HttpHeaders.SET_COOKIE, cookie(STATE_COOKIE, "", FLOW_PATH, Duration.ZERO, http).toString())
                .cacheControl(CacheControl.noStore()).build();
    }

    /** HttpOnly, SameSite=Lax (the callback is a top-level GET), Secure whenever the request came over https. */
    private static ResponseCookie cookie(String name, String value, String path, Duration maxAge, HttpServletRequest http) {
        return ResponseCookie.from(name, value).httpOnly(true).secure(http.isSecure()).sameSite("Lax").path(path)
                .maxAge(maxAge).build();
    }
}
