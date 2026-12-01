package kitchen.sink.demo.service.impl;

import kitchen.sink.demo.dto.response.TokenResponse;
import kitchen.sink.demo.entity.Member;
import kitchen.sink.demo.entity.OAuthClient;
import kitchen.sink.demo.security.AccessResolver;
import kitchen.sink.demo.security.AccessTokenIssuer;
import kitchen.sink.demo.service.SessionTokenIssuer;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;

@Service
public class SessionTokenIssuerImpl implements SessionTokenIssuer {

    private final AccessTokenIssuer accessTokens;
    private final AccessResolver accessResolver;
    private final Clock clock;

    public SessionTokenIssuerImpl(AccessTokenIssuer accessTokens, AccessResolver accessResolver, Clock clock) {
        this.accessTokens = accessTokens;
        this.accessResolver = accessResolver;
        this.clock = clock;
    }

    @Override
    public TokenResponse issue(Member member, OAuthClient client, String sessionId, String refreshSecret,
                               String ipAddress, Instant sessionExpiresAt) {
        Instant now = clock.instant();
        String accessToken = accessTokens.issueAccessToken(member.getEmail(), sessionId, client.getAud(),
                client.getClientId(), ipAddress, now, sessionExpiresAt, accessResolver.resolve(member));
        return new TokenResponse(accessToken, "Bearer", accessTokens.accessTokenTtlSeconds(now, sessionExpiresAt),
                refreshSecret, sessionId);
    }
}
