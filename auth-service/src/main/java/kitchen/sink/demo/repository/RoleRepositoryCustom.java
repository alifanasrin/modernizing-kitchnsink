package kitchen.sink.demo.repository;

import kitchen.sink.demo.entity.Role;

import java.time.Instant;

/** Atomic operations on roles. */
public interface RoleRepositoryCustom {


    /**
     * Replaces the whole permission group (shortcode) list of the role with this name (one atomic update) and returns
     * the role as it is afterwards.
     *
     * @throws kitchen.sink.demo.exception.NotFoundException if no role has this name
     */
    Role replacePermissionsOrThrow(String roleName, java.util.List<String> permissionCodes, Instant now);
}
