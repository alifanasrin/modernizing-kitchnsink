package kitchen.sink.demo.security;

import java.time.Instant;
import java.util.List;

/** Issues the short-lived access token; services depend on this, not on the JWT implementation. */
public interface AccessTokenIssuer {

    /** Name of the claim that carries the session id. */
    String SESSION_CLAIM = "sid";

    /** Name of the claim that carries the authorized party: the {@code client_id} the token was issued to. */
    String AUTHORIZED_PARTY_CLAIM = "azp";

    /** Name of the claim that carries the client IP address the session was started from. */
    String IP_CLAIM = "ip";

    /** Claim with the member's role names. */
    String ROLES_CLAIM = "roles";

    /** Claim with the shortcodes of the member's permission groups. */
    String PERMISSION_GROUPS_CLAIM = "pg";

    /** Claim with the scope of the member's roles ({@code self} or {@code any}). */
    String SCOPE_CLAIM = "scope";

    /** Creates a token without roles or permissions. */
    default String issueAccessToken(String email, String sessionId, List<String> audience, String clientId,
                                    String ipAddress, Instant now, Instant sessionExpiresAt) {
        return issueAccessToken(email, sessionId, audience, clientId, ipAddress, now, sessionExpiresAt, Access.NONE);
    }

    /**
     * Creates a signed access token for the email, session and client IP address. {@code audience} (the {@code aud}
     * list of the client) becomes the {@code aud} claim; without one the token has no {@code aud} and is refused by
     * the decoder. {@code clientId} becomes the {@code azp} claim. The token never outlives its session: it expires at the earlier of
     * {@code now + access token ttl} and {@code sessionExpiresAt}. {@code access} becomes the
     * {@code roles}, {@code pg} and {@code scope} claims.
     */
    String issueAccessToken(String email, String sessionId, List<String> audience, String clientId,
                            String ipAddress, Instant now,
                            Instant sessionExpiresAt, Access access);

    /** Returns the lifetime in seconds of a token issued at {@code now}, capped at the life of the session. */
    long accessTokenTtlSeconds(Instant now, Instant sessionExpiresAt);
}
