package kitchen.sink.demo.security;

import kitchen.sink.demo.entity.Member;
import kitchen.sink.demo.entity.MemberRole;
import kitchen.sink.demo.entity.Role;
import kitchen.sink.demo.repository.MemberRoleRepository;
import kitchen.sink.demo.repository.RoleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Reads the member's roles and their permission groups from MongoDB. A member without known roles has no access. */
@Component
public class RbacAccessResolver implements AccessResolver {

    private static final Logger log = LoggerFactory.getLogger(RbacAccessResolver.class);

    private final MemberRoleRepository memberRoles;
    private final RoleRepository roles;

    public RbacAccessResolver(MemberRoleRepository memberRoles, RoleRepository roles) {
        this.memberRoles = memberRoles;
        this.roles = roles;
    }

    @Override
    public Access resolve(Member member) {
        List<String> roleIds = memberRoles.findByMemberId(member.getId()).stream().map(MemberRole::getRoleId).toList();
        if (roleIds.isEmpty()) {
            log.debug("member {} has no roles", member.getId());
            return Access.NONE;
        }
        List<Role> found = roles.findAllById(roleIds);
        List<Access.RoleGrant> grants = found.stream()
                .sorted(Comparator.comparing(Role::getName))
                .map(role -> new Access.RoleGrant(role.getName(),role.getPermissionCodes(), role.getScope().claim()))
                .toList();
        log.debug("member {} resolved to {} role(s)", member.getId(), grants.size());
        return new Access(grants);
    }


}
