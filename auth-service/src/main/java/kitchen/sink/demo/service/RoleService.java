package kitchen.sink.demo.service;

import kitchen.sink.demo.dto.request.RoleRequest;
import kitchen.sink.demo.dto.response.RoleDetailResponse;
import kitchen.sink.demo.dto.response.RoleResponse;

import java.util.List;

public interface RoleService {

    /**
     * Creates a role with the permission groups and scope of the request. Refused with
     * {@code InvalidRoleRequestException} (400, every problem listed) when a permission group does not exist or the
     * scope is not valid, and with {@code ConflictException} (409) when the name is taken.
     */
    RoleResponse create(RoleRequest request);

    /** Lists every role with the full details (name, shortcode, description) of its permission groups. */
    List<RoleDetailResponse> list();

    /**
     * Deletes the role (its permission groups are part of it), in one transaction. 404 if there is no such role, 409 if
     * any member is still assigned to it.
     */
    void delete(String roleName);
}
