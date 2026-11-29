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
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class MemberRoleServiceImpl implements MemberRoleService {

    private static final Logger log = LoggerFactory.getLogger(MemberRoleServiceImpl.class);

    private final MemberRepository members;
    private final RoleRepository rolesRepository;
    private final MemberRoleRepository memberRolesRepository;
    private final Clock clock;

    public MemberRoleServiceImpl(MemberRepository members, RoleRepository roles, MemberRoleRepository memberRoles,
                                 Clock clock) {
        this.members = members;
        this.rolesRepository = roles;
        this.memberRolesRepository = memberRoles;
        this.clock = clock;
    }

    @Override
    @Transactional
    public MemberRolesResponse assign(String email, List<String> roleNames) {
        List<Role> found = rolesRepository.findByNameIn(roleNames);
        Set<String> foundNames = found.stream().map(Role::getName).collect(Collectors.toSet());
        RoleRequestErrors errors = new RoleRequestErrors()
                .invalidRoles(roleNames.stream().filter(name -> !foundNames.contains(name)).toList());
        if (errors.hasErrors()) {
            log.warn("assign roles refused: {}", errors);
            throw new InvalidRoleRequestException(errors);
        }
        Member member = members.findByEmail(EmailNormalizer.normalize(email)).orElseThrow(() -> {
            log.warn("assign roles refused: no such member");
            return new NotFoundException("Member not found");
        });
        // replace: the roles outside the list go first, then the listed ones are added (the ones held already stay)
        memberRolesRepository.deleteByMemberIdAndRoleIdNotIn(member.getId(), found.stream().map(Role::getId).toList());
        found.forEach(role -> memberRolesRepository.attach(member.getId(), role.getId(), clock.instant()));
        log.info("member {} now has {} role(s)", member.getId(), found.size());
        List<String> roleIds = memberRolesRepository.findByMemberId(member.getId()).stream().map(MemberRole::getRoleId).toList();
        List<String> all = rolesRepository.findAllById(roleIds).stream().map(Role::getName).sorted().toList();
        return new MemberRolesResponse(member.getEmail(), all);
    }
}
