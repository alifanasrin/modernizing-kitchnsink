package kitchen.sink.demo.mapper;

import kitchen.sink.demo.dto.request.RoleRequest;
import kitchen.sink.demo.dto.response.PermissionDetail;
import kitchen.sink.demo.dto.response.RoleDetailResponse;
import kitchen.sink.demo.dto.response.RoleResponse;
import kitchen.sink.demo.entity.Permission;
import kitchen.sink.demo.entity.Role;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Component
public class DefaultRoleMapper implements RoleMapper {

    @Override
    public Role toEntity(RoleRequest request, Instant now) {
        return Role.create(request.name(), request.scope(), request.permissionCodes(), now);
    }

    @Override
    public RoleResponse toResponse(Role role, List<Permission> permissions) {
        return new RoleResponse(role.getName(), permissions.stream().map(Permission::getName).toList(),
                role.getScope().claim());
    }

    @Override
    public RoleDetailResponse toDetailResponse(Role role, Map<String, Permission> byShortcode) {
        List<PermissionDetail> details = role.permissionCodesOrEmpty().stream()
                .map(byShortcode::get).filter(Objects::nonNull)
                .map(this::toDetail)
                .toList();
        return new RoleDetailResponse(role.getName(), role.getScope().claim(), details,
                role.getCreatedAt(), role.getUpdatedAt());
    }

    @Override
    public PermissionDetail toDetail(Permission permission) {
        return new PermissionDetail(permission.getName(), permission.getShortcode(), permission.getDescription());
    }
}
