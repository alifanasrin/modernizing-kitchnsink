package kitchen.sink.member.service.impl;

import java.net.URI;
import feign.FeignException;
import kitchen.sink.member.client.AuthServiceClient;
import kitchen.sink.member.config.OAuthClientProperties;
import kitchen.sink.member.dto.request.TokenRequestDTO;
import kitchen.sink.member.dto.response.TokenResponse;
import kitchen.sink.member.exception.OAuthClientException;
import kitchen.sink.member.service.OAuthClientService;
import kitchen.sink.member.util.Pkce;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

/** Talks to auth-service as the public client {@code app.oauth.client-id}. Never logs codes, verifiers or tokens. */
@Service
public class OAuthClientServiceImpl implements OAuthClientService {

    private static final Logger log = LoggerFactory.getLogger(OAuthClientServiceImpl.class);

    private final OAuthClientProperties properties;
    private final AuthServiceClient authServiceClient;

    public OAuthClientServiceImpl(OAuthClientProperties properties, AuthServiceClient authServiceClient) {
        this.properties = properties;
        this.authServiceClient = authServiceClient;
    }

    @Override
    public Authorization start() {
        String verifier = Pkce.randomValue();
        String state = Pkce.randomValue();
        try {
            ResponseEntity<Void> answer = authServiceClient.authorize(URI.create(properties.authorizeUrl()), "code",
                    properties.clientId(), properties.redirectUri(), Pkce.challengeFor(verifier), "S256", state);
            // a working authorize redirects, which Feign reports as an exception; a 2xx answer is not the login page
            throw new OAuthClientException("authorize_failed",
                    "authorize answered " + answer.getStatusCode().value() + " without a redirect");
        } catch (FeignException e) {
            return fromRedirect(e, verifier, state);
        }
    }

    /** Reads the login page URL and the request id from the 302 of authorize; anything else is a failure. */
    private static Authorization fromRedirect(FeignException answer, String verifier, String state) {
        int status = answer.status();
        if (status <= 0) {
            throw new OAuthClientException("unreachable", "authorize endpoint unreachable", answer);
        }
        if (status == 400) {
            throw new OAuthClientException("invalid_client", "authorize rejected the client (400)");
        }
        String location = header(answer, HttpHeaders.LOCATION);
        String requestId = location == null ? null : UriComponentsBuilder.fromUriString(location).build()
                .getQueryParams().getFirst("request_id");
        if (status < 300 || status >= 400 || requestId == null) {
            throw new OAuthClientException("authorize_failed", "authorize answered " + status + " without a request_id");
        }
        return new Authorization(location, requestId, verifier, state);
    }

    private static String header(FeignException answer, String name) {
        return answer.responseHeaders().entrySet().stream()
                .filter(h -> h.getKey().equalsIgnoreCase(name))
                .flatMap(h -> h.getValue().stream()).findFirst().orElse(null);
    }

    @Override
    public TokenResponse exchange(String code, String verifier) {
        try {
            TokenResponse tokens = authServiceClient.token(URI.create(properties.tokenUrl()),
                    TokenRequestDTO.authorizationCode(code, properties.clientId(), verifier));
            if (tokens == null || tokens.accessToken() == null) {
                throw new OAuthClientException("token_failed", "token response had no access token");
            }
            return tokens;
        } catch (FeignException e) {
            if (e.status() <= 0) {
                throw new OAuthClientException("unreachable", "token endpoint unreachable", e);
            }
            log.warn("token exchange refused with status {}", e.status());
            throw new OAuthClientException("token_failed", "token exchange refused", e);
        }
    }

    @Override
    public void logout(String accessToken) {
        try {
            authServiceClient.logout(URI.create(properties.logoutUrl()), "Bearer " + accessToken);
            log.info("logout: backend session revoked");
        } catch (FeignException e) {
            // status <= 0: auth-service unreachable; otherwise it refused the token (for example 401, expired)
            log.error("logout: auth-service did not revoke the session (status {})", e.status());
            throw new OAuthClientException("logout_failed", "auth-service did not revoke the session", e);
        }
    }
}
