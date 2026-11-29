package kitchen.sink.demo.service.impl;

import kitchen.sink.demo.dto.response.RoleRequestErrors;
import kitchen.sink.demo.dto.response.RoleResponse;
import kitchen.sink.demo.entity.Permission;
import kitchen.sink.demo.entity.Role;
import kitchen.sink.demo.exception.InvalidRoleRequestException;
import kitchen.sink.demo.repository.PermissionRepository;
import kitchen.sink.demo.repository.RoleRepository;
import kitchen.sink.demo.constant.Constant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.*;

/**
 * Replaces the permission groups of a role. It only orchestrates: the repositories hold the MongoDB specifics. The
 * transaction and the retry live here: a write conflict (a transient data access error, for example with a concurrent
 * change of the same permission or role) makes the whole transaction run again, up to 3 attempts, each in its own
 * transaction (see {@code ResilienceConfig} for the ordering). The replace is idempotent, so a retry or a double
 * submit ends in the same state.
 */
@Service
public class RolePermissionService {

    private static final Logger log = LoggerFactory.getLogger(RolePermissionService.class);

    private final RoleRepository roles;
    private final PermissionRepository permissionRepository;
    private final Clock clock;

    public RolePermissionService(RoleRepository roles, PermissionRepository permissions, Clock clock) {
        this.roles = roles;
        this.permissionRepository = permissions;
        this.clock = clock;
    }

    /**
     * Replaces the whole permission group list of the role with the given shortcodes; groups the request leaves out
     * are removed. Refused with 400 ({@code invalidPermissionCodes}, every unknown code) if any code does not exist,
     * and with 404 {@code Role not found} if no role has this name (found and updated in one atomic write).
     */
    @Retryable(includes = TransientDataAccessException.class, maxRetries = 2, delay = 50, jitter = 50)
    @Transactional
    public RoleResponse replace(String roleName, List<String> permissionGroups) {
        RoleRequestErrors errors = new RoleRequestErrors();
        List<String> codes = permissionGroups.stream().distinct().toList();
        errors.invalidPermissionCodes(permissionRepository.findMissing(codes));
        if (errors.hasErrors()) {
            log.warn("replace permission groups refused: {}", errors);
            throw new InvalidRoleRequestException(errors);
        }
        Role role = roles.replacePermissionsOrThrow(roleName, codes, clock.instant());
        log.info("role {} now has {} permission group(s)", roleName, codes.size());
        List<Permission> permissions = permissionRepository.findByShortcodeIn(role.getPermissionCodes());
        List<String> permissionList = new ArrayList<>();
        permissions.forEach(per ->permissionList.add(per.getName()));
        return new RoleResponse(role.getName(), permissionList, role.getScope().claim());
    }

}
