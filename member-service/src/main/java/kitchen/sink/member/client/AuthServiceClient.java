package kitchen.sink.member.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Feign client for auth-service's logout. The target is the full logout URL ({@code app.oauth.logout-url}, for
 * example {@code http://localhost:8080/auth/logout}), so the mapping has no path of its own.
 */
@FeignClient(name = "auth-service-logout", url = "${app.oauth.logout-url}")
public interface AuthServiceClient {

    /**
     * Revokes the session of the given access token at auth-service.
     *
     * @param authorization the full header value, {@code Bearer <access token>}; never logged
     * @throws feign.FeignException on any non-2xx answer (for example 401 for an expired token) or when
     *                              auth-service cannot be reached
     */
    @PostMapping
    void logout(@RequestHeader("Authorization") String authorization);
}
