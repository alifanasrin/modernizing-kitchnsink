package kitchen.sink.demo.repository;

import java.time.Instant;

/** Atomic operations on roles. */
public interface RoleRepositoryCustom {


    /**
     * Replaces the whole permission group (shortcode) list of the role (one atomic update).
     *
     * @throws kitchen.sink.demo.exception.NotFoundException if the role does not exist (any more)
     */
    void replacePermissionsOrThrow(String roleId, java.util.List<String> permissionCodes, Instant now);
}
