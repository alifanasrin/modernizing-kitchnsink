package kitchen.sink.member.client;

import java.net.URI;
import kitchen.sink.member.dto.request.TokenRequestDTO;
import kitchen.sink.member.dto.response.TokenResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Feign client for every call this service makes to auth-service: authorize, token exchange and logout. Each endpoint
 * has its own configured URL ({@code app.oauth.authorize-url}, {@code token-url}, {@code logout-url}), so every method
 * takes the target {@link URI} as its first argument and Feign sends the request there; the {@code url} of the
 * annotation is only the default that Feign requires.
 *
 * <p>Authorize answers with a 302 that must be read and not followed, so this client is configured with
 * {@code follow-redirects: false} (see {@code application.yaml}); Feign reports any non-2xx answer, that 302
 * included, as a {@link feign.FeignException} carrying the status and the response headers.
 */
@FeignClient(name = "auth-service", url = "${app.oauth.baseUrl}")
public interface AuthServiceClient {

    /**
     * Starts the authorization code + PKCE flow. A working authorize answers 302 (thrown as a
     * {@link feign.FeignException} with the {@code Location} header); a 2xx answer is unexpected.
     */
    @GetMapping
    ResponseEntity<Void> authorize(URI authorizeUrl,
                                   @RequestParam("response_type") String responseType,
                                   @RequestParam("client_id") String clientId,
                                   @RequestParam("redirect_uri") String redirectUri,
                                   @RequestParam("code_challenge") String codeChallenge,
                                   @RequestParam("code_challenge_method") String codeChallengeMethod,
                                   @RequestParam("state") String state);

    /** Swaps the authorization code and the PKCE verifier for tokens; the body is the JSON of {@link TokenRequestDTO}. */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    TokenResponse token(URI tokenUrl, @RequestBody TokenRequestDTO request);

    /**
     * Revokes the session of the given access token at auth-service.
     *
     * @param authorization the full header value, {@code Bearer <access token>}; never logged
     * @throws feign.FeignException on any non-2xx answer (for example 401 for an expired token) or when
     *                              auth-service cannot be reached
     */
    @PostMapping
    void logout(URI logoutUrl, @RequestHeader("Authorization") String authorization);
}
