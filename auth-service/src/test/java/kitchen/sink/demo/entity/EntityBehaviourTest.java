package kitchen.sink.demo.entity;

import kitchen.sink.demo.enumeration.Scope;
import kitchen.sink.demo.exception.NotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EntityBehaviourTest {

    static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");
    // the example from RFC 7636 appendix B
    static final String VERIFIER = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk";
    static final String CHALLENGE = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM";

    @Test
    @DisplayName("Role: create stamps both times, a null code list reads as empty, grants checks a shortcode")
    void role() {
        Role role = Role.create("EDITOR", Scope.SELF, List.of("pv"), NOW);
        assertThat(role.getCreatedAt()).isEqualTo(NOW);
        assertThat(role.grants("pv")).isTrue();
        assertThat(role.grants("ru")).isFalse();
        assertThat(new Role("r", "X", Scope.SELF, null, NOW, NOW).permissionCodesOrEmpty()).isEmpty();
    }

    @Test
    @DisplayName("Member: only an active member with a password can log in")
    void member() {
        Member withPassword = new Member("a@b.c", "1234567890", "Ann", "Lee", "$2a$h");
        Member noPassword = new Member("a@b.c", "1234567890", "Ann", "Lee");
        Member deactivated = new Member("a@b.c", "1234567890", "Ann", "Lee", "$2a$h");
        ReflectionTestUtils.setField(deactivated, "deactivatedAt", NOW);

        assertThat(withPassword.canLogIn()).isTrue();
        assertThat(noPassword.canLogIn()).isFalse();
        assertThat(deactivated.canLogIn()).isFalse();
    }

    @Test
    @DisplayName("AuthorizationGrant: provenBy needs the same client and a matching verifier")
    void grant() {
        AuthorizationGrant grant = new AuthorizationGrant(null, "spa", "https://app/cb", CHALLENGE, NOW, NOW.plusSeconds(60));

        assertThat(grant.provenBy("spa", VERIFIER)).isTrue();
        assertThat(grant.provenBy("other", VERIFIER)).isFalse();
        assertThat(grant.provenBy("spa", VERIFIER.replace('d', 'e'))).isFalse();
    }

    @Test
    @DisplayName("NotFoundException factories carry the client-safe messages")
    void notFound() {
        assertThat(NotFoundException.member()).hasMessage("Member not found");
        assertThat(NotFoundException.role()).hasMessage("Role not found");
    }
}
