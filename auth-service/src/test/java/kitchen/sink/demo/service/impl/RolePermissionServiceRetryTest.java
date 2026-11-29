package kitchen.sink.demo.service.impl;

import kitchen.sink.demo.config.ResilienceConfig;
import kitchen.sink.demo.exception.InvalidRoleRequestException;
import kitchen.sink.demo.entity.Role;
import kitchen.sink.demo.enumeration.Scope;
import kitchen.sink.demo.repository.PermissionRepository;
import kitchen.sink.demo.repository.RoleRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.TransientClientSessionException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The real proxies: a write conflict re-runs the whole method, each attempt in its own transaction. */
class RolePermissionServiceRetryTest {

    static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    static final AtomicInteger BEGUN = new AtomicInteger();
    static final AtomicInteger COMMITTED = new AtomicInteger();
    static final AtomicInteger ROLLED_BACK = new AtomicInteger();

    @Configuration
    @EnableTransactionManagement
    @Import(ResilienceConfig.class)
    static class TestConfig {
        @Bean RoleRepository roles() { return mock(RoleRepository.class); }
        @Bean PermissionRepository permissions() { return mock(PermissionRepository.class); }
        @Bean Clock clock() { return Clock.fixed(NOW, ZoneOffset.UTC); }
        @Bean RolePermissionService service(RoleRepository r, PermissionRepository p, Clock c) {
            return new RolePermissionService(r, p, c);
        }

        @Bean PlatformTransactionManager transactionManager() {
            return new AbstractPlatformTransactionManager() {
                @Override protected Object doGetTransaction() { return new Object(); }
                @Override protected void doBegin(Object tx, TransactionDefinition d) { BEGUN.incrementAndGet(); }
                @Override protected void doCommit(DefaultTransactionStatus s) { COMMITTED.incrementAndGet(); }
                @Override protected void doRollback(DefaultTransactionStatus s) { ROLLED_BACK.incrementAndGet(); }
            };
        }
    }

    private static TransientClientSessionException writeConflict() {
        return new TransientClientSessionException("WriteConflict", null);
    }

    private AnnotationConfigApplicationContext context() {
        BEGUN.set(0);
        COMMITTED.set(0);
        ROLLED_BACK.set(0);
        return new AnnotationConfigApplicationContext(TestConfig.class);
    }

    @Test
    @Tag("critical")
    void aWriteConflict_isRetried_eachAttemptInANewTransaction() {
        try (var ctx = context()) {
            PermissionRepository permissions = ctx.getBean(PermissionRepository.class);
            when(ctx.getBean(RoleRepository.class).replacePermissionsOrThrow("EDITOR", List.of("pv"), NOW))
                    .thenReturn(new Role("r1", "EDITOR", Scope.SELF, List.of("pv"), NOW, NOW));
            when(permissions.findByShortcodeIn(any())).thenReturn(List.of(
                    new kitchen.sink.demo.entity.Permission("p1", "profile:view", "pv", "View profiles", NOW, NOW)));
            doThrow(writeConflict()).doThrow(writeConflict()).doReturn(List.of()).when(permissions).findMissing(List.of("pv"));

            var response = ctx.getBean(RolePermissionService.class).replace("EDITOR", List.of("pv"));

            assertThat(response.permissions()).containsExactly("profile:view");
            verify(permissions, times(3)).findMissing(List.of("pv"));
            assertThat(BEGUN.get()).isEqualTo(3);
            assertThat(ROLLED_BACK.get()).isEqualTo(2);
            assertThat(COMMITTED.get()).isEqualTo(1);
        }
    }

    @Test
    @Tag("critical")
    void aPersistentWriteConflict_isGivenUpAfterThreeAttempts() {
        try (var ctx = context()) {
            PermissionRepository permissions = ctx.getBean(PermissionRepository.class);
            doThrow(writeConflict()).when(permissions).findMissing(List.of("pv"));

            assertThatThrownBy(() -> ctx.getBean(RolePermissionService.class).replace("EDITOR", List.of("pv")))
                    .isInstanceOf(TransientClientSessionException.class); // the last failure is rethrown as it is

            verify(permissions, times(3)).findMissing(List.of("pv"));
            assertThat(BEGUN.get()).isEqualTo(3);
            assertThat(COMMITTED.get()).isZero();
        }
    }

    @Test
    void aBadRequest_isNotRetried() {
        try (var ctx = context()) {
            when(ctx.getBean(PermissionRepository.class).findMissing(List.of("zz"))).thenReturn(List.of("zz"));

            assertThatThrownBy(() -> ctx.getBean(RolePermissionService.class).replace("EDITOR", List.of("zz")))
                    .isInstanceOf(InvalidRoleRequestException.class);

            assertThat(BEGUN.get()).isEqualTo(1);
        }
    }
}
