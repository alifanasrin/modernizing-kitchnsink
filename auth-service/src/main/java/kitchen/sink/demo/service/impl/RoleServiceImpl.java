package kitchen.sink.demo.service.impl;

import kitchen.sink.demo.dto.request.RoleRequest;
import kitchen.sink.demo.dto.response.RoleRequestErrors;
import kitchen.sink.demo.dto.response.PermissionDetail;
import kitchen.sink.demo.dto.response.RoleDetailResponse;
import kitchen.sink.demo.dto.response.RoleResponse;
import kitchen.sink.demo.entity.Permission;
import kitchen.sink.demo.entity.Role;
import kitchen.sink.demo.enumeration.Scope;
import kitchen.sink.demo.exception.ConflictException;
import kitchen.sink.demo.exception.InvalidRoleRequestException;
import kitchen.sink.demo.exception.NotFoundException;
import kitchen.sink.demo.repository.MemberRoleRepository;
import kitchen.sink.demo.repository.PermissionRepository;
import kitchen.sink.demo.repository.RoleRepository;
import kitchen.sink.demo.service.RoleService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class RoleServiceImpl implements RoleService {

    private static final Logger log = LoggerFactory.getLogger(RoleServiceImpl.class);

    private final PermissionRepository permissionRepository;
    private final RoleRepository rolesRepository;
    private final MemberRoleRepository memberRoles;
    private final Clock clock;

    public RoleServiceImpl(PermissionRepository permissionRepository, RoleRepository roles,
                           MemberRoleRepository memberRoles, Clock clock) {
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
        RoleRequestErrors errors = new RoleRequestErrors()
                .invalidPermissionCodes(permissionRepository.findMissing(request.permissionCodes()));
        if (errors.hasErrors()) {
            throw new InvalidRoleRequestException(errors);
        }
        Instant now = clock.instant();
        role = new Role(null, request.name(),
                request.scope(), request.permissionCodes(), now, now);
        rolesRepository.save(role);
        List<Permission> permissions = permissionRepository.findByShortcodeIn(role.getPermissionCodes());
       List<String> permissionList = new ArrayList<>();
        permissions.forEach(per ->permissionList.add(per.getName()));
        return new RoleResponse(role.getName(), permissionList, role.getScope().claim());
         }

    @Override
    public List<RoleDetailResponse> list() {
        log.info("list role request received");
        List<Role> all = rolesRepository.findAll();
        Set<String> codes = all.stream()
                .flatMap(r -> r.getPermissionCodes() == null ? Stream.<String>empty() : r.getPermissionCodes().stream())
                .collect(Collectors.toSet());
        Map<String, Permission> byCode = permissionRepository.findByShortcodeIn(codes).stream()
                .collect(Collectors.toMap(Permission::getShortcode, Function.identity()));
        log.debug("listing {} roles", all.size());
        return all.stream().map(r -> new RoleDetailResponse(r.getName(), r.getScope().claim(),
                (r.getPermissionCodes() == null ? List.<String>of() : r.getPermissionCodes()).stream()
                        .map(byCode::get).filter(Objects::nonNull)
                        .map(p -> new PermissionDetail(p.getName(), p.getShortcode(), p.getDescription()))
                        .toList(),
                r.getCreatedAt(), r.getUpdatedAt())).toList();
    }

    /**
     * The check and the delete share one transaction, and attaching a member writes the role document too
     * ({@code RoleRepositoryCustom#touch}), so an attach that commits between the check and the delete makes one of the
     * two transactions fail with a write conflict instead of leaving a member on a deleted role. Needs a replica set.
     */
    //todo:: how to handle write conflict
    @Override
    @Transactional
    public void delete(String roleName) {
        Role role = rolesRepository.findByName(roleName)
                .orElseThrow(() -> {
                    log.warn("role deletion refused: no such role");
                    return new NotFoundException("Role not found");
                });
        if (memberRoles.existsByRoleId(role.getId())) {
            log.warn("role {} deletion refused: members are assigned to it", role.getId());
            throw new ConflictException("Role is assigned to members");
        }
        rolesRepository.delete(role);
        log.info("role {} deleted", role.getId());
    }


}
