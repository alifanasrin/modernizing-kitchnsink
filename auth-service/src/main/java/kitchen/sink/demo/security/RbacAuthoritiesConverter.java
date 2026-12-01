package kitchen.sink.demo.security;

import kitchen.sink.demo.enumeration.Scope;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Turns the token's {@code roles} claim, a list of {@code {role, pgs, scope}} objects, into authorities:
 * {@code ROLE_<role>} for each role and {@code <pg>:<scope>} for each permission name of the role, for example
 * {@code profile:view:any}. An {@code any} scope also gets the {@code :self} authority, since reaching any member
 * includes oneself. Entries that are not objects, have no role name or have an unknown scope grant nothing, so a bad
 * claim never grants anything.
 */
public class RbacAuthoritiesConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        Set<GrantedAuthority> authorities = new LinkedHashSet<>();
        if (!(jwt.getClaim(AccessTokenIssuer.ROLES_CLAIM) instanceof Collection<?> roles)) {
            return authorities;
        }
        for (Object entry : roles) {
            if (!(entry instanceof Map<?, ?> grant) || !(grant.get("role") instanceof String role) || role.isBlank()) {
                continue;
            }
            authorities.add(new SimpleGrantedAuthority("ROLE_" + role));
            Scope scope = grant.get("scope") instanceof String s ? Scope.fromClaim(s).orElse(null) : null;
            if (scope == null || !(grant.get("pgs") instanceof Collection<?> pgs)) {
                continue;
            }
            for (Object pg : pgs) {
                if (pg instanceof String name && !name.isBlank()) {
                    authorities.add(new SimpleGrantedAuthority(name + ":" + scope.claim()));
                    if (scope == Scope.ANY) {
                        authorities.add(new SimpleGrantedAuthority(name + ":" + Scope.SELF.claim()));
                    }
                }
            }
        }
        return authorities;
    }
}
