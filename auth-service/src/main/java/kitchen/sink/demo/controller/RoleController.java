package kitchen.sink.demo.controller;

import jakarta.validation.Valid;
import kitchen.sink.demo.dto.request.RoleRequest;
import kitchen.sink.demo.dto.response.RoleDetailResponse;
import kitchen.sink.demo.dto.response.RoleResponse;
import kitchen.sink.demo.service.RoleService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Role management. Create needs {@code role:update}, list needs {@code role:view}, delete needs {@code role:delete} (the {@code @PreAuthorize} rules below). */
@RestController
@RequestMapping("/roles")
public class RoleController {

    private final RoleService roleService;

    public RoleController(RoleService roleService) {
        this.roleService = roleService;
    }

    @PreAuthorize("hasAuthority('role:update:any')")
    @PostMapping
    public ResponseEntity<RoleResponse> create(@Valid @RequestBody RoleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(roleService.create(request));
    }

    @PreAuthorize("hasAuthority('role:view:any')")
    @GetMapping
    public ResponseEntity<List<RoleDetailResponse>> list() {
        return ResponseEntity.ok(roleService.list());
    }

    /** Needs the role:delete group with scope any. */
    @PreAuthorize("hasAuthority('role:delete:any')")
    @DeleteMapping("/{roleName}")
    public ResponseEntity<Void> delete(@PathVariable String roleName) {
        roleService.delete(roleName);
        return ResponseEntity.noContent().build();
    }


}
