package kitchen.sink.demo.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * The problems of a role request, one entry per kind, each with what was wrong: {@code invalidRole} is the role name
 * that does not exist, {@code invalidRoles} the role names (of a list) that do not exist, {@code invalidPermissionCodes}
 * the permission codes that do not exist. Only the entries that
 * apply are in the JSON. Services collect problems with the fluent methods and throw
 * {@code InvalidRoleRequestException} when {@link #hasErrors()}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RoleRequestErrors {

    private String invalidRole;
    private List<String> invalidRoles;
    private List<String> invalidPermissionCodes;

    /** Records the role name that does not exist (an empty string if none was sent). */
    public RoleRequestErrors invalidRole(String roleName) {
        this.invalidRole = roleName == null ? "" : roleName;
        return this;
    }

    /** Records the role names that do not exist; nothing is recorded for an empty list. */
    public RoleRequestErrors invalidRoles(List<String> roleNames) {
        if (roleNames != null && !roleNames.isEmpty()) {
            this.invalidRoles = List.copyOf(roleNames);
        }
        return this;
    }

    /** Records the permission codes that do not exist; nothing is recorded for an empty list. */
    public RoleRequestErrors invalidPermissionCodes(List<String> codes) {
        if (codes != null && !codes.isEmpty()) {
            this.invalidPermissionCodes = List.copyOf(codes);
        }
        return this;
    }

    public boolean hasErrors() {
        return invalidRole != null || invalidRoles != null || invalidPermissionCodes != null;
    }

    public String getInvalidRole() {
        return invalidRole;
    }

    public List<String> getInvalidRoles() {
        return invalidRoles;
    }

    public List<String> getInvalidPermissionCodes() {
        return invalidPermissionCodes;
    }

    @Override
    public String toString() {
        return "RoleRequestErrors{invalidRole=" + (invalidRole != null) + ", invalidRoles="
                + (invalidRoles == null ? 0 : invalidRoles.size()) + ", invalidPermissionCodes="
                + (invalidPermissionCodes == null ? 0 : invalidPermissionCodes.size()) + "}";
    }
}
