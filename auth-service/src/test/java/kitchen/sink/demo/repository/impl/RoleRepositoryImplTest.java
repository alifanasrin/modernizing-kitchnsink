package kitchen.sink.demo.repository.impl;

import kitchen.sink.demo.entity.Role;
import kitchen.sink.demo.enumeration.Scope;
import kitchen.sink.demo.exception.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoleRepositoryImplTest {

    static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Mock MongoTemplate mongo;
    RoleRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        repository = new RoleRepositoryImpl(mongo);
    }

    @Test
    @Tag("critical")
    void replacePermissionsOrThrow_setsTheWholeListAndTheTime_onTheRoleWithThatName_andReturnsTheUpdatedRole() {
        Role updated = new Role("r1", "EDITOR", Scope.SELF, List.of("pv", "pr"), NOW, NOW);
        when(mongo.findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(Role.class)))
                .thenReturn(updated);

        Role result = repository.replacePermissionsOrThrow("EDITOR", List.of("pv", "pr"), NOW);

        assertThat(result).isSameAs(updated);
        ArgumentCaptor<Query> query = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<Update> update = ArgumentCaptor.forClass(Update.class);
        ArgumentCaptor<FindAndModifyOptions> options = ArgumentCaptor.forClass(FindAndModifyOptions.class);
        verify(mongo).findAndModify(query.capture(), update.capture(), options.capture(), eq(Role.class));
        assertThat(query.getValue().getQueryObject().get("name")).isEqualTo("EDITOR");
        assertThat(update.getValue().getUpdateObject().get("$set"))
                .isEqualTo(new org.bson.Document("permissionCodes", List.of("pv", "pr")).append("updatedAt", NOW));
        assertThat(options.getValue().isReturnNew()).isTrue();
    }

    @Test
    @Tag("critical")
    void replacePermissionsOrThrow_throwsNotFound_whenNoRoleHasThatName() {
        when(mongo.findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(Role.class)))
                .thenReturn(null);

        assertThatThrownBy(() -> repository.replacePermissionsOrThrow("GHOST", List.of("pv"), NOW))
                .isInstanceOf(NotFoundException.class).hasMessageContaining("GHOST");
    }
}
