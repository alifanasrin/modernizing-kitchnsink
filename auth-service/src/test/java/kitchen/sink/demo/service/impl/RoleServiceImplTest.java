package kitchen.sink.demo.service.impl;

import kitchen.sink.demo.dto.request.RoleRequest;
import kitchen.sink.demo.dto.response.RoleRequestErrors;
import kitchen.sink.demo.dto.response.RoleResponse;
import kitchen.sink.demo.dto.response.PermissionDetail;
import kitchen.sink.demo.dto.response.RoleDetailResponse;
import kitchen.sink.demo.entity.Permission;
import kitchen.sink.demo.entity.Role;
import kitchen.sink.demo.enumeration.Scope;
import kitchen.sink.demo.exception.ConflictException;
import kitchen.sink.demo.exception.InvalidRoleRequestException;
import kitchen.sink.demo.repository.PermissionRepository;
import kitchen.sink.demo.repository.RoleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoleServiceImplTest {

    static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Mock PermissionRepository permissionRepositoryCustom; // a PermissionRepository is a PermissionRepositoryCustom
    @Mock RoleRepository roles;
    @Mock kitchen.sink.demo.repository.MemberRoleRepository memberRoles;
    RoleServiceImpl service;

    private final RoleRequest request = new RoleRequest("Editor", List.of("pv", "pr"), Scope.SELF);

    @BeforeEach
    void setUp() {
        service = new RoleServiceImpl(permissionRepositoryCustom, roles, memberRoles, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @Tag("critical")
    void create_savesTheRoleWithItsPermissionCodes_whenTheNameIsFreeAndEveryCodeExists() {
        when(roles.findByName("Editor")).thenReturn(Optional.empty());
        when(permissionRepositoryCustom.findMissing(List.of("pv", "pr"))).thenReturn(List.of());
        when(permissionRepositoryCustom.findByShortcodeIn(List.of("pv", "pr"))).thenReturn(List.of(
                permission("profile:view", "pv", "View profiles"), permission("profile:read", "pr", "Read own profile")));

        RoleResponse response = service.create(request);

        ArgumentCaptor<Role> saved = ArgumentCaptor.forClass(Role.class);
        verify(roles).save(saved.capture());
        assertThat(saved.getValue().getName()).isEqualTo("Editor");
        assertThat(saved.getValue().getPermissionCodes()).containsExactly("pv", "pr");
        assertThat(saved.getValue().getScope()).isEqualTo(Scope.SELF);
        // the injected clock stamps the role, not the system time
        assertThat(saved.getValue().getCreatedAt()).isEqualTo(NOW);
        assertThat(saved.getValue().getUpdatedAt()).isEqualTo(NOW);
        assertThat(response).isEqualTo(new RoleResponse("Editor", List.of("profile:view", "profile:read"), "self"));
    }

    @Test
    @Tag("critical")
    void create_refusesATakenName_with409_beforeCheckingThePermissionCodes() {
        when(roles.findByName("Editor")).thenReturn(Optional.of(new Role("r1", "Editor", Scope.SELF, List.of(), NOW, NOW)));

        assertThatThrownBy(() -> service.create(request)).isInstanceOf(ConflictException.class)
                .hasMessage("Role Already Exist");

        verifyNoInteractions(permissionRepositoryCustom);
        verify(roles, never()).save(any(Role.class));
    }

    @Test
    @Tag("critical")
    void create_namesEveryUnknownPermissionCode_andSavesNothing() {
        when(roles.findByName("Editor")).thenReturn(Optional.empty());
        when(permissionRepositoryCustom.findMissing(List.of("pv", "pr"))).thenReturn(List.of("pv", "pr"));

        assertThatThrownBy(() -> service.create(request)).isInstanceOf(InvalidRoleRequestException.class)
                .satisfies(e -> {
                    RoleRequestErrors errors = ((InvalidRoleRequestException) e).getErrors();
                    assertThat(errors.getInvalidPermissionCodes()).containsExactly("pv", "pr");
                    assertThat(errors.getInvalidRole()).isNull();
                });

        verify(roles, never()).save(any(Role.class));
    }

    @Test
    void create_runsInOneTransaction() throws Exception {
        assertThat(RoleServiceImpl.class.getMethod("create", RoleRequest.class)
                .isAnnotationPresent(org.springframework.transaction.annotation.Transactional.class)).isTrue();
    }

    private static Permission permission(String name, String code, String description) {
        return new Permission("p-" + code, name, code, description, NOW, NOW);
    }

    @Test
    @Tag("critical")
    void list_returnsEveryRoleWithTheFullDetailsOfItsPermissions_readFromOneQuery() {
        Role editor = new Role("r1", "EDITOR", Scope.SELF, List.of("pv", "pr"), NOW, NOW);
        Role admin = new Role("r2", "ADMIN", Scope.ANY, List.of("pv", "ru"), NOW, NOW);
        when(roles.findAll()).thenReturn(List.of(editor, admin));
        when(permissionRepositoryCustom.findByShortcodeIn(java.util.Set.of("pv", "pr", "ru"))).thenReturn(List.of(
                permission("profile:view", "pv", "View profiles"), permission("profile:read", "pr", "Read own profile"),
                permission("role:update", "ru", "Change roles")));

        List<RoleDetailResponse> result = service.list();

        assertThat(result).containsExactly(
                new RoleDetailResponse("EDITOR", "self", List.of(
                        new PermissionDetail("profile:view", "pv", "View profiles"),
                        new PermissionDetail("profile:read", "pr", "Read own profile")), NOW, NOW),
                new RoleDetailResponse("ADMIN", "any", List.of(
                        new PermissionDetail("profile:view", "pv", "View profiles"),
                        new PermissionDetail("role:update", "ru", "Change roles")), NOW, NOW));
        verify(permissionRepositoryCustom).findByShortcodeIn(any());
    }

    @Test
    void list_leavesOutACodeWithNoPermissionDocument_andShowsNoPermissionsForARoleWithNoCodes() {
        Role stale = new Role("r1", "STALE", Scope.SELF, List.of("pv", "zz"), NOW, NOW);
        Role empty = new Role("r2", "EMPTY", Scope.SELF, null, NOW, NOW);
        when(roles.findAll()).thenReturn(List.of(stale, empty));
        when(permissionRepositoryCustom.findByShortcodeIn(java.util.Set.of("pv", "zz")))
                .thenReturn(List.of(permission("profile:view", "pv", "View profiles")));

        List<RoleDetailResponse> result = service.list();

        assertThat(result).extracting(RoleDetailResponse::name).containsExactly("STALE", "EMPTY");
        assertThat(result.get(0).permissions()).containsExactly(new PermissionDetail("profile:view", "pv", "View profiles"));
        assertThat(result.get(1).permissions()).isEmpty();
    }

    @Test
    void list_returnsAnEmptyList_whenThereAreNoRoles() {
        when(roles.findAll()).thenReturn(List.of());

        assertThat(service.list()).isEmpty();
    }

    @Test
    @Tag("critical")
    void delete_removesTheRole_whenNoMemberHasIt() {
        Role role = new Role("r1", "EDITOR", Scope.SELF, List.of(), NOW, NOW);
        when(roles.findByName("EDITOR")).thenReturn(Optional.of(role));
        when(memberRoles.existsByRoleId("r1")).thenReturn(false);

        service.delete("EDITOR");

        org.mockito.InOrder order = org.mockito.Mockito.inOrder(memberRoles, roles);
        order.verify(memberRoles).existsByRoleId("r1");
        order.verify(roles).delete(role);
    }

    @Test
    @Tag("critical")
    void delete_refusesWith409_whenAMemberIsAssigned_andDeletesNothing() {
        Role role = new Role("r1", "EDITOR", Scope.SELF, List.of(), NOW, NOW);
        when(roles.findByName("EDITOR")).thenReturn(Optional.of(role));
        when(memberRoles.existsByRoleId("r1")).thenReturn(true);

        assertThatThrownBy(() -> service.delete("EDITOR")).isInstanceOf(ConflictException.class)
                .hasMessage("Role is assigned to members");

        verify(roles, never()).delete(any(Role.class));
    }

    @Test
    @Tag("critical")
    void delete_returns404_whenThereIsNoSuchRole() {
        when(roles.findByName("GHOST")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete("GHOST"))
                .isInstanceOf(kitchen.sink.demo.exception.NotFoundException.class).hasMessage("Role not found");
        assertThatThrownBy(() -> service.delete("  "))
                .isInstanceOf(kitchen.sink.demo.exception.NotFoundException.class);

        verifyNoInteractions(memberRoles);
    }

    @Test
    void delete_runsInOneTransaction() throws Exception {
        org.assertj.core.api.Assertions.assertThat(
                RoleServiceImpl.class.getMethod("delete", String.class)
                        .isAnnotationPresent(org.springframework.transaction.annotation.Transactional.class)).isTrue();
    }
}
