package kitchen.sink.demo.security;

import kitchen.sink.demo.enumeration.Scope;

import java.util.List;

/**
 * What a member may do, as carried in the access token: the role names ({@code roles}), the shortcodes of the
 * permission groups ({@code pg}) and the scope ({@code scope}). With several roles the scope is the widest of them.
 */
public record Access(List<String> roles, List<String> permissionGroups, Scope scope) {

    /** No roles, no permissions. */
    public static final Access NONE = new Access(List.of(), List.of(), Scope.SELF);
}
