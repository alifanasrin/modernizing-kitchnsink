package kitchen.sink.member.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * This service as an OAuth 2 public client of auth-service, bound from {@code app.oauth.*}: the registered client id and
 * redirect URI, auth-service's authorize, token and logout endpoints and its hosted register page.
 */
@ConfigurationProperties(prefix = "app.oauth")
public record OAuthClientProperties(String clientId, String redirectUri, String authorizeUrl, String tokenUrl,
                                    String registerUrl, String logoutUrl) {
}
