package kitchen.sink.member.service.impl;

import java.net.URI;
import java.net.http.HttpClient;
import java.util.Map;
import feign.FeignException;
import kitchen.sink.member.client.AuthServiceClient;
import kitchen.sink.member.config.OAuthClientProperties;
import kitchen.sink.member.dto.response.TokenResponse;
import kitchen.sink.member.exception.OAuthClientException;
import kitchen.sink.member.service.OAuthClientService;
import kitchen.sink.member.util.Pkce;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

/** Talks to auth-service as the public client {@code app.oauth.client-id}. Never logs codes, verifiers or tokens. */
@Service
public class OAuthClientServiceImpl implements OAuthClientService {

    private static final Logger log = LoggerFactory.getLogger(OAuthClientServiceImpl.class);

    private final OAuthClientProperties properties;
    private final RestClient restClient;
    private final AuthServiceClient authServiceClient;

    public OAuthClientServiceImpl(OAuthClientProperties properties, AuthServiceClient authServiceClient) {
        this.properties = properties;
        this.authServiceClient = authServiceClient;
        // the 302 from /oauth2/authorize is read, not followed
        HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
        this.restClient = RestClient.builder().requestFactory(new JdkClientHttpRequestFactory(http)).build();
    }

    @Override
    public Authorization start() {
        String verifier = Pkce.randomValue();
        String state = Pkce.randomValue();
        URI authorize = UriComponentsBuilder.fromUriString(properties.authorizeUrl())
                .queryParam("response_type", "code")
                .queryParam("client_id", properties.clientId())
                .queryParam("redirect_uri", properties.redirectUri())
                .queryParam("code_challenge", Pkce.challengeFor(verifier))
                .queryParam("code_challenge_method", "S256")
                .queryParam("state", state)
                .build().encode().toUri();
        try {
            return restClient.get().uri(authorize).exchange((request, response) -> {
                HttpStatusCode status = response.getStatusCode();
                if (status.value() == 400) {
                    throw new OAuthClientException("invalid_client", "authorize rejected the client (400)");
                }
                String location = response.getHeaders().getFirst(HttpHeaders.LOCATION);
                String requestId = location == null ? null : UriComponentsBuilder.fromUriString(location).build()
                        .getQueryParams().getFirst("request_id");
                if (!status.is3xxRedirection() || requestId == null) {
                    throw new OAuthClientException("authorize_failed", "authorize answered " + status.value() + " without a request_id");
                }
                return new Authorization(location, requestId, verifier, state);
            });
        } catch (RestClientException e) {
            throw new OAuthClientException("unreachable", "authorize endpoint unreachable", e);
        }
    }

    @Override
    public TokenResponse exchange(String code, String verifier) {
        Map<String, String> body = Map.of("grantType", "authorization_code", "code", code,
                "clientId", properties.clientId(), "codeVerifier", verifier);
        try {
            TokenResponse tokens = restClient.post().uri(properties.tokenUrl()).contentType(MediaType.APPLICATION_JSON)
                    .body(body).retrieve().body(TokenResponse.class);
            if (tokens == null || tokens.accessToken() == null) {
                throw new OAuthClientException("token_failed", "token response had no access token");
            }
            return tokens;
        } catch (OAuthClientException e) {
            throw e;
        } catch (org.springframework.web.client.RestClientResponseException e) {
            log.warn("token exchange refused with status {}", e.getStatusCode().value());
            throw new OAuthClientException("token_failed", "token exchange refused", e);
        } catch (RestClientException e) {
            throw new OAuthClientException("unreachable", "token endpoint unreachable", e);
        }
    }

    @Override
    public void logout(String accessToken) {
        try {
            authServiceClient.logout("Bearer " + accessToken);
            log.info("logout: backend session revoked");
        } catch (FeignException e) {
            // status <= 0: auth-service unreachable; otherwise it refused the token (for example 401, expired)
            log.error("logout: auth-service did not revoke the session (status {}), only local cookies cleared", e.status());
        }
    }
}
