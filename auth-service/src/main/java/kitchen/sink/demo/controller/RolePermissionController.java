package kitchen.sink.demo.controller;

import kitchen.sink.demo.dto.request.AttachPermissionGroupsRequest;
import kitchen.sink.demo.dto.response.RoleResponse;
import kitchen.sink.demo.service.RolePermissionService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Replaces the permission groups of a role. Needs the {@code role:update} permission group (the {@code @PreAuthorize} rule below). */
@RestController
@RequestMapping("/roles/{roleName}/permission-codes")
public class RolePermissionController {

    private final RolePermissionService rolePermissionService;

    public RolePermissionController(RolePermissionService rolePermissionService) {
        this.rolePermissionService = rolePermissionService;
    }

    @PreAuthorize("hasAuthority('role:update:any')")
    @PutMapping
    public ResponseEntity<RoleResponse> replace(@PathVariable String roleName, @RequestBody AttachPermissionGroupsRequest request) {
        return ResponseEntity.ok(rolePermissionService.replace(roleName, request.permissionGroups()));
    }
}
