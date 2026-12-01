package kitchen.sink.demo.security;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RbacAuthoritiesConverterTest {

    private final RbacAuthoritiesConverter converter = new RbacAuthoritiesConverter();

    private static Jwt jwt(Map<String, Object> claims) {
        return new Jwt("t", Instant.now(), Instant.now().plusSeconds(60), Map.of("alg", "RS256"), claims);
    }

    private List<String> authorities(Map<String, Object> claims) {
        return converter.convert(jwt(claims)).stream().map(GrantedAuthority::getAuthority).toList();
    }

    private static Map<String, Object> grant(String role, List<String> pgs, String scope) {
        return Map.of("role", role, "pgs", pgs, "scope", scope);
    }

    @Test
    @Tag("critical")
    void anyScope_grantsTheAnyAndTheSelfAuthority() {
        assertThat(authorities(Map.of("roles", List.of(grant("ADMIN", List.of("profile:view"), "any")))))
                .containsExactlyInAnyOrder("ROLE_ADMIN", "profile:view:any", "profile:view:self");
    }

    @Test
    @Tag("critical")
    void selfScope_grantsOnlyTheSelfAuthority() {
        assertThat(authorities(Map.of("roles", List.of(grant("USER", List.of("profile:read", "profile:update"), "self")))))
                .containsExactlyInAnyOrder("ROLE_USER", "profile:read:self", "profile:update:self");
    }

    @Test
    @Tag("critical")
    void permissionNamesMayContainColonsAndDots() {
        assertThat(authorities(Map.of("roles", List.of(grant("OPS", List.of("a:b.c"), "any")))))
                .containsExactlyInAnyOrder("ROLE_OPS", "a:b.c:any", "a:b.c:self");
    }

    @Test
    @Tag("critical")
    void unknownScopeOrMalformedEntry_grantsNoPermission() {
        assertThat(authorities(Map.of("roles", List.of(grant("X", List.of("profile:view"), "root")))))
                .containsExactly("ROLE_X");
        assertThat(authorities(Map.of("roles", List.of("ADMIN", Map.of("pgs", List.of("profile:view"), "scope", "any")))))
                .isEmpty();
        assertThat(authorities(Map.of("roles", "ADMIN"))).isEmpty();
    }

    @Test
    @Tag("critical")
    void eachRoleKeepsItsOwnScope() {
        assertThat(authorities(Map.of("roles", List.of(
                grant("ADMIN", List.of("profile:view"), "any"), grant("USER", List.of("profile:update"), "self")))))
                .containsExactlyInAnyOrder("ROLE_ADMIN", "ROLE_USER", "profile:view:any", "profile:view:self",
                        "profile:update:self");
    }

    @Test
    void tokenWithoutRbacClaims_hasNoAuthorities() {
        assertThat(authorities(Map.of("sub", "ann@example.com"))).isEmpty();
    }
}
