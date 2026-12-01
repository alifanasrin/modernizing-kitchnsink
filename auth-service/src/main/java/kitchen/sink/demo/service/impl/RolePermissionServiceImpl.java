package kitchen.sink.demo.service.impl;

import kitchen.sink.demo.dto.response.RoleRequestErrors;
import kitchen.sink.demo.dto.response.RoleResponse;
import kitchen.sink.demo.entity.Permission;
import kitchen.sink.demo.entity.Role;
import kitchen.sink.demo.exception.InvalidRoleRequestException;
import kitchen.sink.demo.exception.NotFoundException;
import kitchen.sink.demo.mapper.RoleMapper;
import kitchen.sink.demo.repository.PermissionRepository;
import kitchen.sink.demo.repository.RoleRepository;
import kitchen.sink.demo.service.RolePermissionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Replaces the permission groups of a role. It only orchestrates: the repositories hold the MongoDB specifics. The
 * transaction lives here; there is no automatic retry, so a write conflict surfaces as an error and the caller may
 * repeat the request. The replace is idempotent, so a repeat or a double submit ends in the same state.
 */
@Service
public class RolePermissionServiceImpl implements RolePermissionService {

    private static final Logger log = LoggerFactory.getLogger(RolePermissionServiceImpl.class);

    private final RoleRepository roles;
    private final PermissionRepository permissionRepository;
    private final RoleMapper roleMapper;
    private final Clock clock;

    public RolePermissionServiceImpl(RoleRepository roles, PermissionRepository permissions, RoleMapper roleMapper,
                                     Clock clock) {
        this.roleMapper = roleMapper;
        this.roles = roles;
        this.permissionRepository = permissions;
        this.clock = clock;
    }

    /**
     * Replaces the whole permission group list of the role with the given shortcodes; groups the request leaves out
     * are removed. Refused with 400 ({@code invalidPermissionCodes}, every unknown code) if any code does not exist,
     * and with 404 {@code Role not found} if no role has this name (found and updated in one atomic write).
     */
    @Transactional
    public RoleResponse replace(String roleName, List<String> permissionGroups) {
        RoleRequestErrors errors = new RoleRequestErrors();
        List<String> codes = permissionGroups.stream().distinct().toList();
        errors.invalidPermissionCodes(missingPermGroup(codes, permissionRepository.findByShortcodeIn(codes)));
        if (errors.hasErrors()) {
            log.warn("replace permission groups refused: {}", errors);
            throw new InvalidRoleRequestException(errors);
        }
        Role role = roles.replacePermissions(roleName, codes, clock.instant());
        if(role==null){
            throw NotFoundException.role();
        }
        log.info("role {} now has {} permission group(s)", roleName, codes.size());
        return roleMapper.toResponse(role, permissionRepository.findByShortcodeIn(role.getPermissionCodes()));
    }

    /** The requested codes that no permission in {@code existing} has, in the order requested. */
    private static List<String> missingPermGroup(List<String> requested, Collection<Permission> existing) {
        Set<String> found = existing.stream().map(Permission::getShortcode).collect(Collectors.toSet());
        return requested.stream().filter(code -> !found.contains(code)).toList();
    }

}
