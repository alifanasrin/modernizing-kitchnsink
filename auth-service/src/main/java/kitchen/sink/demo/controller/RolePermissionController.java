package kitchen.sink.demo.controller;

import kitchen.sink.demo.dto.request.AttachPermissionGroupsRequest;
import kitchen.sink.demo.dto.response.RoleResponse;
import kitchen.sink.demo.service.impl.RolePermissionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Replaces the permission groups of a role. Needs the {@code role:update} permission group (rule in SecurityConfig). */
@RestController
@RequestMapping("/roles/{roleName}/permission-codes")
public class RolePermissionController {

    private final RolePermissionService rolePermissionService;

    public RolePermissionController(RolePermissionService rolePermissionService) {
        this.rolePermissionService = rolePermissionService;
    }

    @PutMapping
    ResponseEntity<RoleResponse> replace(@PathVariable String roleName, @RequestBody AttachPermissionGroupsRequest request) {
        return ResponseEntity.ok(rolePermissionService.replace(roleName, request.permissionGroups()));
    }
}
