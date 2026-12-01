package kitchen.sink.demo.security;

import java.util.List;
import java.util.Map;

/**
 * What a member may do, as carried in the access token's {@code roles} claim: one {@link RoleGrant} per role, each with
 * the role name, the permission names ({@code pgs}, for example {@code profile:view}) and the role's single scope
 * ({@code self} or {@code any}). Nothing is parsed out of a delimited string, so permission names may contain
 * {@code :} or {@code .}.
 */
public record Access(List<RoleGrant> roles) {

    /** No roles, no permissions. */
    public static final Access NONE = new Access(List.of());

    /** One role of the member: its name, its permission names and its scope claim. */
    public record RoleGrant(String role, List<String> pgs, String scope) {

        Map<String, Object> toClaim() {
            return Map.of("role", role, "pgs", pgs, "scope", scope);
        }
    }

    /** The value of the {@code roles} claim: a JSON array of {@code {role, pgs, scope}} objects. */
    public List<Map<String, Object>> toClaim() {
        return roles.stream().map(RoleGrant::toClaim).toList();
    }
}
