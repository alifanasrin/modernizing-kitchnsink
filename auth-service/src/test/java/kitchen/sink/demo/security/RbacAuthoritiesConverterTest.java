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

    @Test
    @Tag("critical")
    void anyScope_grantsTheAnyAndTheSelfAuthority() {
        assertThat(authorities(Map.of("roles", List.of("ADMIN"), "pg", List.of("pv"), "scope", "any")))
                .containsExactlyInAnyOrder("ROLE_ADMIN", "profile:view:any", "profile:view:self");
    }

    @Test
    @Tag("critical")
    void selfScope_grantsOnlyTheSelfAuthority() {
        assertThat(authorities(Map.of("roles", List.of("USER"), "pg", List.of("pr", "pu"), "scope", "self")))
                .containsExactlyInAnyOrder("ROLE_USER", "profile:read:self", "profile:update:self");
    }

    @Test
    @Tag("critical")
    void unknownShortcodeOrScope_grantsNothing() {
        assertThat(authorities(Map.of("pg", List.of("zz"), "scope", "any"))).isEmpty();
        assertThat(authorities(Map.of("pg", List.of("pv"), "scope", "root"))).isEmpty();
        assertThat(authorities(Map.of("pg", List.of("pv")))).isEmpty();
    }

    @Test
    void tokenWithoutRbacClaims_hasNoAuthorities() {
        assertThat(authorities(Map.of("sub", "ann@example.com"))).isEmpty();
    }
}
