package kitchen.sink.member.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Turns the RBAC claims of an auth-service access token into authorities: {@code ROLE_<name>} for each role in
 * {@code roles}, and for each shortcode in {@code pg} the authority {@code <permission>:<scope>}, for example
 * {@code profile:view:any} ({@code scope} is {@code self} or {@code any}; any also grants the {@code :self}
 * authority). Unknown shortcodes and scopes are ignored, so a bad claim never grants anything. The shortcodes must
 * match auth-service's {@code PermissionDefinition}.
 */
public class RbacAuthoritiesConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

    public static final String ROLES_CLAIM = "roles";
    public static final String PERMISSION_GROUPS_CLAIM = "pg";
    public static final String SCOPE_CLAIM = "scope";

    private static final String SELF = "self";
    private static final String ANY = "any";

    /** Shortcode (the {@code pg} claim) to full permission name. */
    private static final Map<String, String> PERMISSIONS = Map.of(
            "pr", "profile:read",
            "pu", "profile:update",
            "pv", "profile:view",
            "ad", "account:deactivate",
            "rv", "role:view",
            "ru", "role:update",
            "rd", "role:delete");

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        List<String> roles = jwt.getClaimAsStringList(ROLES_CLAIM);
        if (roles != null) {
            roles.forEach(r -> authorities.add(new SimpleGrantedAuthority("ROLE_" + r)));
        }
        String scope = jwt.getClaimAsString(SCOPE_CLAIM);
        List<String> groups = jwt.getClaimAsStringList(PERMISSION_GROUPS_CLAIM);
        if (groups == null || !(SELF.equals(scope) || ANY.equals(scope))) {
            return authorities;
        }
        for (String code : groups) {
            String permission = PERMISSIONS.get(code);
            if (permission == null) {
                continue;
            }
            authorities.add(new SimpleGrantedAuthority(permission + ":" + scope));
            if (ANY.equals(scope)) {
                authorities.add(new SimpleGrantedAuthority(permission + ":" + SELF));
            }
        }
        return authorities;
    }
}
