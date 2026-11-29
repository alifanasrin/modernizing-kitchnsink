package kitchen.sink.demo.security;

import kitchen.sink.demo.enumeration.Scope;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Turns the token's RBAC claims into authorities: {@code ROLE_<name>} for each role, and for each permission group
 * {@code <permission>:<scope>}, for example {@code profile:view:any}. A token with scope {@code any} also gets the
 * {@code :self} authority of each group, since reaching any member includes oneself. Unknown shortcodes and scopes
 * are ignored, so a bad claim never grants anything.
 */
public class RbacAuthoritiesConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        List<String> roles = jwt.getClaimAsStringList(AccessTokenIssuer.ROLES_CLAIM);
        if (roles != null) {
            roles.forEach(r -> authorities.add(new SimpleGrantedAuthority("ROLE_" + r)));
        }
        List<String> groups = jwt.getClaimAsStringList(AccessTokenIssuer.PERMISSION_GROUPS_CLAIM);
        Scope scope = Scope.fromClaim(jwt.getClaimAsString(AccessTokenIssuer.SCOPE_CLAIM)).orElse(null);
        if (groups != null && scope != null) {
            for (String code : groups) {
                PermissionDefinition.fromShortcode(code).ifPresent(p -> {
                    authorities.add(new SimpleGrantedAuthority(p.permission() + ":" + scope.claim()));
                    if (scope == Scope.ANY) {
                        authorities.add(new SimpleGrantedAuthority(p.permission() + ":" + Scope.SELF.claim()));
                    }
                });
            }
        }
        return authorities;
    }
}
