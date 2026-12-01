package kitchen.sink.demo.service.impl;

import kitchen.sink.demo.dto.request.RoleRequest;
import kitchen.sink.demo.dto.response.RoleRequestErrors;
import kitchen.sink.demo.dto.response.RoleDetailResponse;
import kitchen.sink.demo.dto.response.RoleResponse;
import kitchen.sink.demo.entity.Permission;
import kitchen.sink.demo.entity.Role;
import kitchen.sink.demo.enumeration.Scope;
import kitchen.sink.demo.exception.ConflictException;
import kitchen.sink.demo.exception.InvalidRoleRequestException;
import kitchen.sink.demo.exception.NotFoundException;
import kitchen.sink.demo.mapper.RoleMapper;
import kitchen.sink.demo.repository.MemberRoleRepository;
import kitchen.sink.demo.repository.PermissionRepository;
import kitchen.sink.demo.repository.RoleRepository;
import kitchen.sink.demo.service.RoleService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class RoleServiceImpl implements RoleService {

    private static final Logger log = LoggerFactory.getLogger(RoleServiceImpl.class);

    private final PermissionRepository permissionRepository;
    private final RoleRepository rolesRepository;
    private final MemberRoleRepository memberRoles;
    private final RoleMapper roleMapper;
    private final Clock clock;

    public RoleServiceImpl(PermissionRepository permissionRepository, RoleRepository roles,
                           MemberRoleRepository memberRoles, RoleMapper roleMapper, Clock clock) {
        this.roleMapper = roleMapper;
        this.permissionRepository = permissionRepository;
        this.rolesRepository = roles;
        this.memberRoles = memberRoles;
        this.clock = clock;
    }

    @Override
    @Transactional
    public RoleResponse create(RoleRequest request) {
        log.info("create role request received");
        Role role = rolesRepository.findByName(request.name())
                .orElse(null);
        if(role!=null){
            log.info("role with the name already exist");
            throw new ConflictException("Role Already Exist");
        }
        List<Permission> permissions = permissionRepository.findByShortcodeIn(request.permissionCodes());
        RoleRequestErrors errors = new RoleRequestErrors()
                .invalidPermissionCodes(missingPermGroup(request.permissionCodes(), permissions));
        if (errors.hasErrors()) {
            throw new InvalidRoleRequestException(errors);
        }
        role = roleMapper.toEntity(request, clock.instant());
        rolesRepository.save(role);
        return roleMapper.toResponse(role, permissions);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoleDetailResponse> list() {
        log.info("list role request received");
        List<Role> all = rolesRepository.findAll();
        Set<String> codes = all.stream()
                .flatMap(r -> r.permissionCodesOrEmpty().stream())
                .collect(Collectors.toSet());
        Map<String, Permission> byCode = permissionRepository.findByShortcodeIn(codes).stream()
                .collect(Collectors.toMap(Permission::getShortcode, Function.identity()));
        log.debug("listing {} roles", all.size());
        return all.stream().map(r -> roleMapper.toDetailResponse(r, byCode)).toList();
    }

    /**
     * The check and the delete share one transaction, and attaching a member writes the role document too
     * ({@code RoleRepositoryCustom#touch}), so an attach that commits between the check and the delete makes one of the
     * two transactions fail with a write conflict instead of leaving a member on a deleted role. Needs a replica set.
     */
    @Override
    @Transactional
    public void delete(String roleName) {
        Role role = rolesRepository.findByName(roleName)
                .orElseThrow(() -> {
                    log.warn("role deletion refused: no such role");
                    return NotFoundException.role();
                });
        if (memberRoles.existsByRoleId(role.getId())) {
            log.warn("role {} deletion refused: members are assigned to it", role.getId());
            throw new ConflictException("Role is assigned to members");
        }
        rolesRepository.delete(role);
        log.info("role {} deleted", role.getId());
    }

    /** The requested codes that no permission in {@code existing} has, in the order requested. */
    private static List<String> missingPermGroup(List<String> requested, Collection<Permission> existing) {
        Set<String> found = existing.stream().map(Permission::getShortcode).collect(Collectors.toSet());
        return requested.stream().filter(code -> !found.contains(code)).toList();
    }


}
