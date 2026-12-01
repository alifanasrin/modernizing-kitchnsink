package kitchen.sink.demo.mapper;

import kitchen.sink.demo.dto.request.RoleRequest;
import kitchen.sink.demo.dto.response.PermissionDetail;
import kitchen.sink.demo.dto.response.RoleDetailResponse;
import kitchen.sink.demo.dto.response.RoleResponse;
import kitchen.sink.demo.entity.Permission;
import kitchen.sink.demo.entity.Role;
import kitchen.sink.demo.enumeration.Scope;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultRoleMapperTest {

    static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");
    final DefaultRoleMapper mapper = new DefaultRoleMapper();
    final Permission view = new Permission("p1", "profile:view", "pv", "View profiles", NOW, NOW);

    @Test
    @DisplayName("toEntity builds a new role with the timestamps set")
    void toEntity() {
        Role role = mapper.toEntity(new RoleRequest("EDITOR", List.of("pv"), Scope.SELF), NOW);

        assertThat(role.getId()).isNull();
        assertThat(role.getName()).isEqualTo("EDITOR");
        assertThat(role.getPermissionCodes()).containsExactly("pv");
        assertThat(role.getCreatedAt()).isEqualTo(NOW);
        assertThat(role.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    @DisplayName("toResponse lists the permission names and the scope claim")
    void toResponse() {
        Role role = new Role("r1", "EDITOR", Scope.ANY, List.of("pv"), NOW, NOW);

        assertThat(mapper.toResponse(role, List.of(view))).isEqualTo(new RoleResponse("EDITOR", List.of("profile:view"), "any"));
    }

    @Test
    @DisplayName("toDetailResponse leaves out unknown codes and copes with a null code list")
    void toDetailResponse() {
        Role stale = new Role("r1", "STALE", Scope.SELF, List.of("pv", "zz"), NOW, NOW);
        Role empty = new Role("r2", "EMPTY", Scope.SELF, null, NOW, NOW);

        assertThat(mapper.toDetailResponse(stale, Map.of("pv", view))).isEqualTo(new RoleDetailResponse("STALE", "self",
                List.of(new PermissionDetail("profile:view", "pv", "View profiles")), NOW, NOW));
        assertThat(mapper.toDetailResponse(empty, Map.of("pv", view)).permissions()).isEmpty();
    }
}
