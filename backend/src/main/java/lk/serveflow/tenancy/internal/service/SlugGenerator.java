package lk.serveflow.tenancy.internal.service;

import java.security.SecureRandom;
import java.text.Normalizer;
import java.util.Locale;
import java.util.random.RandomGenerator;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

/**
 * Turns a business name into a tenant slug that satisfies {@code ck_tenants_slug}
 * ({@code ^[a-z0-9]+(-[a-z0-9]+)*$}, at most 60 characters; FR-010).
 *
 * <p>Accents are stripped and every run of other characters becomes one hyphen. Names with no
 * Latin letters or digits, such as most Sinhala and Tamil names, yield nothing, so they fall
 * back to {@code restaurant-<6 random lower-case alphanumerics>}.
 */
@Component
public class SlugGenerator {

    public static final int MAX_LENGTH = 60;
    static final String FALLBACK_PREFIX = "restaurant-";
    static final int FALLBACK_RANDOM_LENGTH = 6;

    private static final String ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789";
    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern NON_ALPHANUMERIC = Pattern.compile("[^a-z0-9]+");

    private final RandomGenerator random;

    public SlugGenerator() {
        this(new SecureRandom());
    }

    SlugGenerator(RandomGenerator random) {
        this.random = random;
    }

    /** The base slug for {@code name}; never empty. */
    public String slugify(String name) {
        String slug = name == null ? "" : Normalizer.normalize(name, Normalizer.Form.NFKD);
        slug = COMBINING_MARKS.matcher(slug).replaceAll("");
        slug = slug.toLowerCase(Locale.ROOT);
        slug = NON_ALPHANUMERIC.matcher(slug).replaceAll("-");
        slug = trimHyphens(slug);
        if (slug.length() > MAX_LENGTH) {
            slug = trimHyphens(slug.substring(0, MAX_LENGTH));
        }
        return slug.isEmpty() ? fallback() : slug;
    }

    /**
     * {@code base} for {@code n == 1}, otherwise {@code base-n}, shortening {@code base} so the
     * result still fits in {@value #MAX_LENGTH} characters.
     */
    public static String withSuffix(String base, int n) {
        if (n < 1) {
            throw new IllegalArgumentException("n must be >= 1");
        }
        if (n == 1) {
            return base;
        }
        String suffix = "-" + n;
        String head = base.length() + suffix.length() > MAX_LENGTH
            ? trimHyphens(base.substring(0, MAX_LENGTH - suffix.length()))
            : base;
        return head + suffix;
    }

    private String fallback() {
        StringBuilder slug = new StringBuilder(FALLBACK_PREFIX);
        for (int i = 0; i < FALLBACK_RANDOM_LENGTH; i++) {
            slug.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return slug.toString();
    }

    private static String trimHyphens(String value) {
        int start = 0;
        int end = value.length();
        while (start < end && value.charAt(start) == '-') {
            start++;
        }
        while (end > start && value.charAt(end - 1) == '-') {
            end--;
        }
        return value.substring(start, end);
    }
}
