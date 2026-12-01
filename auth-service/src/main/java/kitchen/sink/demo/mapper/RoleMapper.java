package kitchen.sink.demo.mapper;

import kitchen.sink.demo.dto.request.RoleRequest;
import kitchen.sink.demo.dto.response.PermissionDetail;
import kitchen.sink.demo.dto.response.RoleDetailResponse;
import kitchen.sink.demo.dto.response.RoleResponse;
import kitchen.sink.demo.entity.Permission;
import kitchen.sink.demo.entity.Role;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Converts between {@link Role} and its request/response DTOs, so entities never leave the service layer. */
public interface RoleMapper {

    /** A new role from a create request, stamped with {@code now}. */
    Role toEntity(RoleRequest request, Instant now);

    /** The role with the full names of its permissions (in the order given). */
    RoleResponse toResponse(Role role, List<Permission> permissions);

    /** The role with the details of each of its permission groups; a code missing from {@code byShortcode} is left out. */
    RoleDetailResponse toDetailResponse(Role role, Map<String, Permission> byShortcode);

    PermissionDetail toDetail(Permission permission);
}
