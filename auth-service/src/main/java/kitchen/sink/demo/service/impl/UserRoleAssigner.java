package kitchen.sink.demo.service.impl;

import kitchen.sink.demo.constant.RoleNames;
import kitchen.sink.demo.repository.MemberRoleRepository;
import kitchen.sink.demo.repository.RoleRepository;
import kitchen.sink.demo.service.DefaultRoleAssigner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;

/** The default role is {@code USER}. If no such role exists yet the member simply has no role (and no access). */
@Service
public class UserRoleAssigner implements DefaultRoleAssigner {

    private static final Logger log = LoggerFactory.getLogger(UserRoleAssigner.class);

    private final RoleRepository roles;
    private final MemberRoleRepository memberRoles;
    private final Clock clock;

    public UserRoleAssigner(RoleRepository roles, MemberRoleRepository memberRoles, Clock clock) {
        this.roles = roles;
        this.memberRoles = memberRoles;
        this.clock = clock;
    }

    @Override
    public void assignTo(String memberId) {
        roles.findByName(RoleNames.USER).ifPresentOrElse(
                role -> memberRoles.attach(memberId, role.getId(), clock.instant()),
                () -> log.warn("default role {} does not exist, member {} has no role", RoleNames.USER, memberId));
    }
}
