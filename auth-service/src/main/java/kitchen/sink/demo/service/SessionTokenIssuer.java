package kitchen.sink.demo.service;

import kitchen.sink.demo.dto.response.TokenResponse;
import kitchen.sink.demo.entity.Member;
import kitchen.sink.demo.entity.OAuthClient;

import java.time.Instant;

/**
 * Builds the {@link TokenResponse} of a session: the access token (audience and {@code azp} from the client, claims
 * from the member's roles, lifetime capped at the session's expiry) around a given refresh secret. Shared by every
 * grant that hands out tokens. It stores nothing.
 */
public interface SessionTokenIssuer {

    TokenResponse issue(Member member, OAuthClient client, String sessionId, String refreshSecret, String ipAddress,
                        Instant sessionExpiresAt);
}
