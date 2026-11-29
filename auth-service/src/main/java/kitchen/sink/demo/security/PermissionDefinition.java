package kitchen.sink.demo.security;

import java.util.Arrays;
import java.util.Optional;

/**
 * The permission groups the service knows: the full permission name (stored in {@code permissions.name} and
 * referenced by roles), the shortcode that goes into the token's {@code pg} claim, and a description. The
 * {@code permissions} collection is seeded from this by migration V017; tokens carry only shortcodes, so mapping them
 * back to a permission needs no database access.
 */
public enum PermissionDefinition {
    PROFILE_READ("profile:read", "pr", "Read the caller's own profile"),
    PROFILE_UPDATE("profile:update", "pu", "Update a profile"),
    PROFILE_VIEW("profile:view", "pv", "View profiles"),
    ACCOUNT_DEACTIVATE("account:deactivate", "ad", "Deactivate an account"),
    ROLE_VIEW("role:view", "rv", "View roles"),
    ROLE_UPDATE("role:update", "ru", "Update roles"),
    ROLE_DELETE("role:delete", "rd", "Delete roles");

    private final String permission;
    private final String shortcode;
    private final String description;

    PermissionDefinition(String permission, String shortcode, String description) {
        this.permission = permission;
        this.shortcode = shortcode;
        this.description = description;
    }

    public String permission() {
        return permission;
    }

    public String shortcode() {
        return shortcode;
    }

    public String description() {
        return description;
    }

    public static Optional<PermissionDefinition> fromShortcode(String shortcode) {
        return Arrays.stream(values()).filter(p -> p.shortcode.equals(shortcode)).findFirst();
    }
}
