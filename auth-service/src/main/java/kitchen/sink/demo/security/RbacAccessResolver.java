package kitchen.sink.demo.security;

import kitchen.sink.demo.entity.Member;
import kitchen.sink.demo.entity.MemberRole;
import kitchen.sink.demo.entity.Role;
import kitchen.sink.demo.enumeration.Scope;
import kitchen.sink.demo.repository.MemberRoleRepository;
import kitchen.sink.demo.repository.RoleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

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
        Scope scope = found.stream().map(Role::getScope).reduce(Scope::widest).orElse(Scope.SELF);
        List<String> shortcodes = found.stream().map(Role::getPermissionCodes).filter(Objects::nonNull)
                .flatMap(List::stream).distinct().sorted(Comparator.naturalOrder()).toList();
        List<String> roleNames = found.stream().map(Role::getName).sorted().toList();
        log.debug("member {} resolved to roles {} with {} permission group(s), scope {}",
                member.getId(), roleNames, shortcodes.size(), scope);
        return new Access(roleNames, shortcodes, scope);
    }
}
//todo:: how to give a member a list of roles?
