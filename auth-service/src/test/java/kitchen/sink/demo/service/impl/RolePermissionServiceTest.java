package kitchen.sink.demo.service.impl;

import kitchen.sink.demo.dto.response.RoleRequestErrors;
import kitchen.sink.demo.dto.response.RoleResponse;
import kitchen.sink.demo.entity.Permission;
import kitchen.sink.demo.entity.Role;
import kitchen.sink.demo.enumeration.Scope;
import kitchen.sink.demo.exception.InvalidRoleRequestException;
import kitchen.sink.demo.exception.NotFoundException;
import kitchen.sink.demo.repository.PermissionRepository;
import kitchen.sink.demo.repository.RoleRepository;
import kitchen.sink.demo.service.RolePermissionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RolePermissionServiceTest {

    static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Mock RoleRepository roles;
    @Mock PermissionRepository permissions;
    RolePermissionService service;

    @BeforeEach
    void setUp() {
        service = new kitchen.sink.demo.service.impl.RolePermissionServiceImpl(roles, permissions,
                new kitchen.sink.demo.mapper.DefaultRoleMapper(), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @Tag("critical")
    void replace_checksAndLocksThePermissions_thenReplacesTheWholeListOfTheRole() {
        when(roles.replacePermissions("EDITOR", List.of("pv", "pr"), NOW))
                .thenReturn(new Role("r1", "EDITOR", Scope.SELF, List.of("pv", "pr"), NOW, NOW));
        when(permissions.findByShortcodeIn(List.of("pv", "pr"))).thenReturn(List.of(
                new Permission("p1", "profile:view", "pv", "View profiles", NOW, NOW),
                new Permission("p2", "profile:read", "pr", "Read own profile", NOW, NOW)));

        RoleResponse response = service.replace("EDITOR", List.of("pv", "pr", "pv"));

        assertThat(response).isEqualTo(new RoleResponse("EDITOR", List.of("profile:view", "profile:read"), "self"));
    }

    @Test
    @Tag("critical")
    void replace_namesEveryUnknownCode_andChangesNothing() {
        when(permissions.findByShortcodeIn(List.of("zz", "yy", "pv"))).thenReturn(List.of(
                new Permission("p1", "profile:view", "pv", "View profiles", NOW, NOW)));

        assertThatThrownBy(() -> service.replace("EDITOR", List.of("zz", "yy", "pv")))
                .isInstanceOf(InvalidRoleRequestException.class)
                .satisfies(e -> {
                    RoleRequestErrors errors = ((InvalidRoleRequestException) e).getErrors();
                    assertThat(errors.getInvalidPermissionCodes()).containsExactly("zz", "yy");
                });

        verify(roles, never()).replacePermissions(any(), any(), any());
    }

    @Test
    @Tag("critical")
    void replace_returns404_whenNoRoleHasThatName() {
        when(permissions.findByShortcodeIn(List.of("pv"))).thenReturn(List.of(
                new Permission("p1", "profile:view", "pv", "View profiles", NOW, NOW)));
        when(roles.replacePermissions("GHOST", List.of("pv"), NOW)).thenReturn(null);

        assertThatThrownBy(() -> service.replace("GHOST", List.of("pv")))
                .isInstanceOf(NotFoundException.class).hasMessage("Role not found");
    }
}
