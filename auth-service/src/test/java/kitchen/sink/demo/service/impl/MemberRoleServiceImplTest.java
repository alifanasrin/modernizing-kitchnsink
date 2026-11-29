package kitchen.sink.demo.service.impl;

import kitchen.sink.demo.dto.response.MemberRolesResponse;
import kitchen.sink.demo.entity.Member;
import kitchen.sink.demo.exception.InvalidRoleRequestException;
import kitchen.sink.demo.exception.NotFoundException;
import kitchen.sink.demo.repository.MemberRepository;
import kitchen.sink.demo.repository.RoleRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import kitchen.sink.demo.entity.MemberRole;
import kitchen.sink.demo.entity.Role;
import kitchen.sink.demo.enumeration.Scope;
import kitchen.sink.demo.repository.MemberRoleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MemberRoleServiceImplTest {

    static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Mock MemberRepository members;
    @Mock RoleRepository roles;
    @Mock MemberRoleRepository memberRoles;
    MemberRoleServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new MemberRoleServiceImpl(members, roles, memberRoles, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static Member ann() {
        Member m = new Member("ann@example.com", "1234567890", "Ann", "Lee", "$2a$h");
        ReflectionTestUtils.setField(m, "id", "m1");
        return m;
    }

    @Test
    @Tag("critical")
    void attach_mapsTheMemberToTheRole_andReturnsTheRoleNamesOfTheMember() {
        Role editor = new Role("r-editor", "EDITOR", Scope.SELF, null, null, null);
        Role user = new Role("r-user", "USER", Scope.SELF, null, null, null);
        when(roles.findByName("EDITOR")).thenReturn(Optional.of(editor));
        when(members.findByEmail("ann@example.com")).thenReturn(Optional.of(ann()));
        when(memberRoles.findByMemberId("m1")).thenReturn(List.of(
                new MemberRole(null, "m1", "r-user", null), new MemberRole(null, "m1", "r-editor", null)));
        when(roles.findAllById(List.of("r-user", "r-editor"))).thenReturn(List.of(editor, user));

        MemberRolesResponse response = service.attach(" Ann@Example.com ", "EDITOR");

        verify(memberRoles).attach("m1", "r-editor", NOW);
        assertThat(response).isEqualTo(new MemberRolesResponse("ann@example.com", List.of("EDITOR", "USER")));
    }

    @Test
    @Tag("critical")
    void attach_refusesAnUnknownRole_with400InvalidRole_andTouchesNoMember() {
        when(roles.findByName("GHOST")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.attach("ann@example.com", "GHOST"))
                .isInstanceOf(InvalidRoleRequestException.class)
                .satisfies(e -> assertThat(((InvalidRoleRequestException) e).getErrors().getInvalidRole()).isEqualTo("GHOST"));

        verifyNoInteractions(members, memberRoles);
    }

    @Test
    @Tag("critical")
    void attach_treatsAMissingRoleNameAsInvalid() {
        assertThatThrownBy(() -> service.attach("ann@example.com", null))
                .isInstanceOf(InvalidRoleRequestException.class)
                .satisfies(e -> assertThat(((InvalidRoleRequestException) e).getErrors().getInvalidRole()).isEmpty());

        verifyNoInteractions(members, memberRoles);
    }

    @Test
    void attach_returns404_whenThereIsNoSuchMember() {
        when(roles.findByName("EDITOR")).thenReturn(Optional.of(new Role("r-editor", "EDITOR", Scope.SELF, null, null, null)));
        when(members.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.attach("nobody@example.com", "EDITOR"))
                .isInstanceOf(NotFoundException.class).hasMessage("Member not found");

        verifyNoInteractions(memberRoles);
    }

    @Test
    void attach_runsInOneTransaction() throws Exception {
        org.assertj.core.api.Assertions.assertThat(
                MemberRoleServiceImpl.class.getMethod("attach", String.class, String.class)
                        .isAnnotationPresent(org.springframework.transaction.annotation.Transactional.class)).isTrue();
    }

    @Test
    @Tag("critical")
    void assign_replacesAllRolesOfTheMemberWithTheList_andReturnsTheRolesAfterwards() {
        Role editor = new Role("r-editor", "EDITOR", Scope.SELF, null, null, null);
        Role admin = new Role("r-admin", "ADMIN", Scope.ANY, null, null, null);
        Role user = new Role("r-user", "USER", Scope.SELF, null, null, null);
        when(roles.findByNameIn(java.util.Set.of("EDITOR", "ADMIN"))).thenReturn(List.of(editor, admin));
        when(members.findByEmail("ann@example.com")).thenReturn(Optional.of(ann()));
        when(memberRoles.findByMemberId("m1")).thenReturn(List.of(
                new MemberRole(null, "m1", "r-user", null), new MemberRole(null, "m1", "r-editor", null),
                new MemberRole(null, "m1", "r-admin", null)));
        when(roles.findAllById(List.of("r-user", "r-editor", "r-admin"))).thenReturn(List.of(user, editor, admin));

        MemberRolesResponse response = service.assign(" Ann@Example.com ", List.of("EDITOR", "ADMIN", "EDITOR"));

        org.mockito.InOrder order = org.mockito.Mockito.inOrder(memberRoles);
        order.verify(memberRoles).deleteByMemberIdAndRoleIdNotIn("m1", List.of("r-editor", "r-admin"));
        order.verify(memberRoles).attach("m1", "r-editor", NOW);
        order.verify(memberRoles).attach("m1", "r-admin", NOW);
        verify(memberRoles).attach("m1", "r-editor", NOW);
        verify(memberRoles).attach("m1", "r-admin", NOW);
        assertThat(response).isEqualTo(new MemberRolesResponse("ann@example.com", List.of("ADMIN", "EDITOR", "USER")));
        // the response is what the member holds after the change, read back from the mapping
    }

    @Test
    @Tag("critical")
    void assign_namesEveryUnknownRole_andAssignsNothing() {
        Role editor = new Role("r-editor", "EDITOR", Scope.SELF, null, null, null);
        when(roles.findByNameIn(java.util.Set.of("EDITOR", "GHOST", "NOPE"))).thenReturn(List.of(editor));

        assertThatThrownBy(() -> service.assign("ann@example.com", List.of("EDITOR", "GHOST", "NOPE")))
                .isInstanceOf(InvalidRoleRequestException.class)
                .satisfies(e -> {
                    var errors = ((InvalidRoleRequestException) e).getErrors();
                    assertThat(errors.getInvalidRoles()).containsExactly("GHOST", "NOPE");
                    assertThat(errors.getInvalidRole()).isNull();
                });

        verifyNoInteractions(members, memberRoles); // nothing removed, nothing added
    }

    @Test
    void assign_returns404_whenThereIsNoSuchMember() {
        Role editor = new Role("r-editor", "EDITOR", Scope.SELF, null, null, null);
        when(roles.findByNameIn(java.util.Set.of("EDITOR"))).thenReturn(List.of(editor));
        when(members.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.assign("nobody@example.com", List.of("EDITOR")))
                .isInstanceOf(NotFoundException.class).hasMessage("Member not found");

        verifyNoInteractions(memberRoles);
    }

    @Test
    @Tag("critical")
    void assign_withNoRoles_removesEveryRoleOfTheMember() {
        when(members.findByEmail("ann@example.com")).thenReturn(Optional.of(ann()));
        when(memberRoles.findByMemberId("m1")).thenReturn(List.of());
        when(roles.findAllById(List.of())).thenReturn(List.of());

        for (List<String> none : java.util.Arrays.<List<String>>asList(null, List.of())) {
            assertThat(service.assign("ann@example.com", none).roles()).isEmpty();
        }

        verify(memberRoles, org.mockito.Mockito.times(2)).deleteByMemberIdAndRoleIdNotIn("m1", List.of());
        verify(memberRoles, org.mockito.Mockito.never()).attach(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void assign_runsInOneTransaction() throws Exception {
        assertThat(MemberRoleServiceImpl.class.getMethod("assign", String.class, List.class)
                .isAnnotationPresent(org.springframework.transaction.annotation.Transactional.class)).isTrue();
    }
}
