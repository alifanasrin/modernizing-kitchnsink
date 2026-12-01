package kitchen.sink.member.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Turns the {@code roles} claim of an auth-service access token, a list of {@code {role, pgs, scope}} objects, into
 * authorities: {@code ROLE_<role>} for each role and {@code <pg>:<scope>} for each permission name in {@code pgs}, for
 * example {@code profile:view:any} (scope is {@code self} or {@code any}; any also grants the {@code :self}
 * authority). Permission names are taken as they are, so they may contain {@code :} or {@code .}. Entries that are not
 * objects, have no role name or have an unknown scope grant nothing, so a bad claim never grants anything.
 */
public class RbacAuthoritiesConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

    public static final String ROLES_CLAIM = "roles";

    private static final String SELF = "self";
    private static final String ANY = "any";

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        Set<GrantedAuthority> authorities = new LinkedHashSet<>();
        if (!(jwt.getClaim(ROLES_CLAIM) instanceof Collection<?> roles)) {
            return authorities;
        }
        for (Object entry : roles) {
            if (!(entry instanceof Map<?, ?> grant) || !(grant.get("role") instanceof String role) || role.isBlank()) {
                continue;
            }
            authorities.add(new SimpleGrantedAuthority("ROLE_" + role));
            Object scope = grant.get("scope");
            if (!(SELF.equals(scope) || ANY.equals(scope)) || !(grant.get("pgs") instanceof Collection<?> pgs)) {
                continue;
            }
            for (Object pg : pgs) {
                if (pg instanceof String name && !name.isBlank()) {
                    authorities.add(new SimpleGrantedAuthority(name + ":" + scope));
                    if (ANY.equals(scope)) {
                        authorities.add(new SimpleGrantedAuthority(name + ":" + SELF));
                    }
                }
            }
        }
        return authorities;
    }
}
