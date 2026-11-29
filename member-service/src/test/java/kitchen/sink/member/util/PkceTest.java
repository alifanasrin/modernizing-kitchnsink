package kitchen.sink.member.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PkceTest {

    @Test
    void randomValue_is43UrlSafeCharactersWithoutPadding() {
        assertThat(Pkce.randomValue()).hasSize(43).matches("[A-Za-z0-9_-]+");
    }

    @Test
    void randomValue_isDifferentEveryTime() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 100; i++) {
            seen.add(Pkce.randomValue());
        }
        assertThat(seen).hasSize(100);
    }

    @Test
    void challengeFor_matchesTheRfc7636TestVector() {
        assertThat(Pkce.challengeFor("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"))
                .isEqualTo("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM");
    }

    @Test
    void challengeFor_isDeterministicAnd43CharactersLong() {
        String verifier = Pkce.randomValue();
        assertThat(Pkce.challengeFor(verifier)).isEqualTo(Pkce.challengeFor(verifier)).hasSize(43)
                .matches("[A-Za-z0-9_-]+");
    }

    @Test
    void challengeFor_rejectsNull() {
        assertThatThrownBy(() -> Pkce.challengeFor(null)).isInstanceOf(NullPointerException.class);
    }
}
