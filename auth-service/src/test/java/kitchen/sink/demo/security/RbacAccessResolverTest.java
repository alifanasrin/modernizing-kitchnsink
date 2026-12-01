package kitchen.sink.demo.security;

import kitchen.sink.demo.entity.Member;
import kitchen.sink.demo.entity.Role;
import kitchen.sink.demo.enumeration.Scope;
import kitchen.sink.demo.repository.RoleRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RbacAccessResolverTest {

    @Mock kitchen.sink.demo.repository.MemberRoleRepository memberRoles;
    @Mock RoleRepository roles;
    @InjectMocks RbacAccessResolver resolver;

    private static Role role(String id, String name, Scope scope, String... permissionGroups) {
        return new Role(id, name, scope, List.of(permissionGroups), null, null);
    }

    private static Member member() {
        Member m = new Member("ann@example.com", "1234567890", "Ann", "Lee", "$2a$h");
        org.springframework.test.util.ReflectionTestUtils.setField(m, "id", "m1");
        return m;
    }

    private static kitchen.sink.demo.entity.MemberRole mapping(String roleId) {
        return new kitchen.sink.demo.entity.MemberRole(null, "m1", roleId, null);
    }

    @Test
    @Tag("critical")
    void resolve_returnsEachRoleWithItsPermissionShortcodesAndScope() {
        when(memberRoles.findByMemberId("m1")).thenReturn(List.of(mapping("r-user")));
        when(roles.findAllById(List.of("r-user"))).thenReturn(List.of(role("r-user", "USER", Scope.SELF, "pu", "pr")));

        Access access = resolver.resolve(member());

        assertThat(access.roles()).containsExactly(
                new Access.RoleGrant("USER", List.of("pu", "pr"), "self"));
    }

    @Test
    @Tag("critical")
    void resolve_keepsEachRolesOwnScope_andSortsByRoleName() {
        when(memberRoles.findByMemberId("m1")).thenReturn(List.of(mapping("r-user"), mapping("r-admin")));
        when(roles.findAllById(List.of("r-user", "r-admin"))).thenReturn(List.of(
                role("r-user", "USER", Scope.SELF, "pr", "pv"), role("r-admin", "ADMIN", Scope.ANY, "pv", "pu")));

        Access access = resolver.resolve(member());

        // a narrow role is never widened by another role: each keeps its own scope
        assertThat(access.roles()).containsExactly(
                new Access.RoleGrant("ADMIN", List.of("pv", "pu"), "any"),
                new Access.RoleGrant("USER", List.of("pr", "pv"), "self"));
    }

    @Test
    void resolve_passesTheStoredShortcodesThroughUnchanged_evenAnUnknownOne() {
        when(memberRoles.findByMemberId("m1")).thenReturn(List.of(mapping("r-user")));
        when(roles.findAllById(List.of("r-user"))).thenReturn(List.of(role("r-user", "USER", Scope.SELF, "zz", "pr")));

        assertThat(resolver.resolve(member()).roles()).containsExactly(
                new Access.RoleGrant("USER", List.of("zz", "pr"), "self"));
    }

    @Test
    void resolve_givesNoAccess_whenTheMemberHasNoRoles() {
        when(memberRoles.findByMemberId("m1")).thenReturn(List.of());

        Access access = resolver.resolve(member());

        assertThat(access).isEqualTo(Access.NONE);
        verifyNoInteractions(roles);
    }

    @Test
    void resolve_givesNoPermissions_whenTheRoleIsUnknown() {
        when(memberRoles.findByMemberId("m1")).thenReturn(List.of(mapping("gone")));
        when(roles.findAllById(List.of("gone"))).thenReturn(List.of());

        Access access = resolver.resolve(member());

        assertThat(access.roles()).isEmpty();
    }
}
