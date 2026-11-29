package kitchen.sink.demo.service.impl;

import kitchen.sink.demo.dto.response.MemberRolesResponse;
import kitchen.sink.demo.dto.response.RoleRequestErrors;
import kitchen.sink.demo.entity.Member;
import kitchen.sink.demo.entity.MemberRole;
import kitchen.sink.demo.entity.Role;
import kitchen.sink.demo.exception.InvalidRoleRequestException;
import kitchen.sink.demo.exception.NotFoundException;
import kitchen.sink.demo.repository.MemberRepository;
import kitchen.sink.demo.repository.MemberRoleRepository;
import kitchen.sink.demo.repository.RoleRepository;
import kitchen.sink.demo.service.MemberRoleService;
import kitchen.sink.demo.util.EmailNormalizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class MemberRoleServiceImpl implements MemberRoleService {

    private static final Logger log = LoggerFactory.getLogger(MemberRoleServiceImpl.class);

    private final MemberRepository members;
    private final RoleRepository roles;
    private final MemberRoleRepository memberRoles;
    private final Clock clock;

    public MemberRoleServiceImpl(MemberRepository members, RoleRepository roles, MemberRoleRepository memberRoles,
                                 Clock clock) {
        this.members = members;
        this.roles = roles;
        this.memberRoles = memberRoles;
        this.clock = clock;
    }

    /** One transaction, which also writes the role so a concurrent delete of the role conflicts with it. */
    @Override
    @Transactional
    public MemberRolesResponse attach(String email, String roleName) {
        Role role =  roles.findByName(roleName)
                .orElseThrow(() -> {
                    log.warn("attach refused: the role does not exist");
                    return new InvalidRoleRequestException(new RoleRequestErrors().invalidRole(roleName));
                });
        Member member = members.findByEmail(EmailNormalizer.normalize(email)).orElseThrow(() -> {
            log.error("attach refused: no such member");
            return new NotFoundException("Member not found");
        });

        memberRoles.attach(member.getId(), role.getId(), clock.instant());
        log.info("member {} attached to role {}", member.getId(), role.getId());
        List<String> roleIds = memberRoles.findByMemberId(member.getId()).stream().map(MemberRole::getRoleId).toList();
        List<String> names = roles.findAllById(roleIds).stream().map(Role::getName).sorted().toList();
        return new MemberRolesResponse(member.getEmail(), names);
    }

    @Override
    @Transactional
    public MemberRolesResponse assign(String email, List<String> roleNames) {
        Set<String> names = new LinkedHashSet<>();
        if (roleNames != null) {
            roleNames.forEach(name -> names.add(String.valueOf(name)));
        }
        List<Role> found = names.isEmpty() ? List.of() : roles.findByNameIn(names);
        Set<String> foundNames = found.stream().map(Role::getName).collect(Collectors.toSet());
        RoleRequestErrors errors = new RoleRequestErrors()
                .invalidRoles(names.stream().filter(name -> !foundNames.contains(name)).toList());
        if (errors.hasErrors()) {
            log.warn("assign roles refused: {}", errors);
            throw new InvalidRoleRequestException(errors);
        }
        Member member = members.findByEmail(EmailNormalizer.normalize(email)).orElseThrow(() -> {
            log.warn("assign roles refused: no such member");
            return new NotFoundException("Member not found");
        });
        // replace: the roles outside the list go first, then the listed ones are added (the ones held already stay)
        memberRoles.deleteByMemberIdAndRoleIdNotIn(member.getId(), found.stream().map(Role::getId).toList());
        found.forEach(role -> memberRoles.attach(member.getId(), role.getId(), clock.instant()));
        log.info("member {} now has {} role(s)", member.getId(), found.size());
        List<String> roleIds = memberRoles.findByMemberId(member.getId()).stream().map(MemberRole::getRoleId).toList();
        List<String> all = roles.findAllById(roleIds).stream().map(Role::getName).sorted().toList();
        return new MemberRolesResponse(member.getEmail(), all);
    }
}
