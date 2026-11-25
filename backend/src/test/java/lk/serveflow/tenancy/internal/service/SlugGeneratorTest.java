package lk.serveflow.tenancy.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** FR-010: slugs always satisfy {@code ck_tenants_slug} and fit {@code varchar(60)}. */
class SlugGeneratorTest {

    private static final Pattern CK_TENANTS_SLUG = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");
    private static final Pattern FALLBACK = Pattern.compile("^restaurant-[a-z0-9]{6}$");

    private final SlugGenerator generator = new SlugGenerator(new Random(42));

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "Perera Foods                 | perera-foods",
        "  Perera   Foods  & Co.      | perera-foods-co",
        "Café Crème                   | cafe-creme",
        "Ñandú Grill                  | nandu-grill",
        "---Burger___House!!!         | burger-house",
        "7th Lane Kottu               | 7th-lane-kottu",
        "ＡＢＣ　１２３               | abc-123",
        "Kandy කෑම Corner             | kandy-corner",
        "UPPER lower MiXeD            | upper-lower-mixed",
    })
    void slugifiesLatinNames(String name, String expected) {
        assertThat(generator.slugify(name)).isEqualTo(expected).matches(CK_TENANTS_SLUG);
    }

    @ParameterizedTest
    @ValueSource(strings = {"පෙරේරා ආහාර", "பெரேரா உணவகம்", "🍔🍟", "!!!", "   ", ""})
    void namesWithoutLatinLettersOrDigitsFallBackToRandomSlug(String name) {
        assertThat(generator.slugify(name)).matches(FALLBACK).matches(CK_TENANTS_SLUG);
    }

    @Test
    void nullNameFallsBack() {
        assertThat(generator.slugify(null)).matches(FALLBACK);
    }

    @Test
    void fallbackIsRandom() {
        Set<String> slugs = new HashSet<>();
        for (int i = 0; i < 50; i++) {
            slugs.add(generator.slugify("පෙරේරා"));
        }
        assertThat(slugs).hasSizeGreaterThan(45);
    }

    @Test
    void capsAt60CharactersWithoutTrailingHyphen() {
        // 59 letters then a separator: cutting at 60 would leave a trailing hyphen
        String name = "a".repeat(59) + " burger";
        String slug = generator.slugify(name);

        assertThat(slug).isEqualTo("a".repeat(59)).matches(CK_TENANTS_SLUG);
        assertThat(generator.slugify("b".repeat(200))).hasSize(60);
    }

    @Test
    void suffixOneIsTheBase() {
        assertThat(SlugGenerator.withSuffix("perera-foods", 1)).isEqualTo("perera-foods");
    }

    @Test
    void suffixIsAppended() {
        assertThat(SlugGenerator.withSuffix("perera-foods", 2)).isEqualTo("perera-foods-2");
        assertThat(SlugGenerator.withSuffix("perera-foods", 137)).isEqualTo("perera-foods-137");
    }

    @Test
    void suffixShortensLongBaseToFit60() {
        String base = "a".repeat(60);
        assertThat(SlugGenerator.withSuffix(base, 2)).isEqualTo("a".repeat(58) + "-2").hasSize(60);
        assertThat(SlugGenerator.withSuffix(base, 1000)).hasSize(60).endsWith("-1000");
    }

    @Test
    void suffixDoesNotLeaveADoubleHyphenWhenShortening() {
        String base = "a".repeat(57) + "-bc";     // 60 chars; cutting to 58 leaves "...a-"
        String slug = SlugGenerator.withSuffix(base, 2);

        assertThat(slug).isEqualTo("a".repeat(57) + "-2").matches(CK_TENANTS_SLUG);
    }

    @Test
    void suffixRejectsZero() {
        assertThatThrownBy(() -> SlugGenerator.withSuffix("x", 0)).isInstanceOf(IllegalArgumentException.class);
    }
}
