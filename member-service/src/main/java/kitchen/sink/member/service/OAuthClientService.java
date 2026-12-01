package kitchen.sink.member.service;

import kitchen.sink.member.dto.response.TokenResponse;

/** The client side of authorization code + PKCE against auth-service. */
public interface OAuthClientService {

    /**
     * What {@link #start()} produced: the hosted login page URL, auth-service's {@code request_id}, and the secrets
     * the callback needs ({@code verifier}, {@code state}).
     */
    record Authorization(String loginPageUrl, String requestId, String verifier, String state) {
    }

    /** Calls {@code /oauth2/authorize} and reads the login page and request id from its 302. */
    Authorization start();

    /** Swaps the code and the verifier for tokens at {@code /oauth2/token}. */
    TokenResponse exchange(String code, String verifier);

    /**
     * Revokes the session at auth-service's {@code /auth/logout} (through its Feign client). Failures (unreachable or
     * refused) are logged and thrown as an {@link kitchen.sink.member.exception.OAuthClientException} with reason
     * {@code logout_failed}.
     */
    void logout(String accessToken);
}
