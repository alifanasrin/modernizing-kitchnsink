package kitchen.sink.member.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EmailNormalizerTest {

    @ParameterizedTest
    @CsvSource({
            "ann@example.com, ann@example.com",
            "Ann@Example.COM, ann@example.com",
            "'  ann@example.com  ', ann@example.com",
            "'\tANN@EXAMPLE.COM\n', ann@example.com"})
    void normalize_trimsAndLowerCases(String input, String expected) {
        assertThat(EmailNormalizer.normalize(input)).isEqualTo(expected);
    }

    @Test
    void normalize_returnsNullForNull() {
        assertThat(EmailNormalizer.normalize(null)).isNull();
    }

    @Test
    void normalize_returnsEmptyForBlank() {
        assertThat(EmailNormalizer.normalize("   ")).isEmpty();
    }

    @Test
    void normalize_ignoresTheDefaultLocale() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR")); // a Turkish default would turn I into a dotless i
            assertThat(EmailNormalizer.normalize("INFO@EXAMPLE.COM")).isEqualTo("info@example.com");
        } finally {
            Locale.setDefault(previous);
        }
    }
}
