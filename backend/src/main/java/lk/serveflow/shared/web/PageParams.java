package lk.serveflow.shared.web;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import lk.serveflow.shared.exception.ValidationFailedException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Parses the {@code page}, {@code size} and {@code sort} query parameters of a list endpoint (SRS
 * 5.2) into a {@link Pageable}. Controllers take the three parameters as {@code String}s and pass
 * them here, so every bad value gets the same 400 {@code VALIDATION_FAILED} with an {@code errors}
 * entry per parameter.
 *
 * <ul>
 *   <li>{@code page}: 0-based, default 0.</li>
 *   <li>{@code size}: 1 to {@value #MAX_SIZE}, default {@value #DEFAULT_SIZE}.</li>
 *   <li>{@code sort}: {@code field} or {@code field,asc} / {@code field,desc}, where {@code field} is
 *       one of the endpoint's {@link Sorting#fields()}; default {@link Sorting#defaultSort()}.</li>
 * </ul>
 *
 * <p>Ties are broken by {@code id} ascending, so paging through equal sort values is stable.
 */
public final class PageParams {

    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 100;
    static final String TIE_BREAKER = "id";

    private PageParams() {
    }

    /**
     * The sort fields one endpoint accepts.
     *
     * @param fields          API field name → property (JPQL) or column (native query) to sort by
     * @param defaultField    API field used when {@code sort} is absent
     * @param defaultDirection direction used when {@code sort} is absent
     */
    public record Sorting(Map<String, String> fields, String defaultField, Sort.Direction defaultDirection) {

        public Sorting {
            fields = Map.copyOf(Objects.requireNonNull(fields, "fields"));
            Objects.requireNonNull(defaultDirection, "defaultDirection");
            if (!fields.containsKey(defaultField)) {
                throw new IllegalArgumentException("Default sort field " + defaultField + " is not sortable");
            }
        }

        /** Sorting where the API names are also the property names. */
        public static Sorting of(String defaultField, Sort.Direction defaultDirection, String... fields) {
            Map<String, String> map = new LinkedHashMap<>();
            for (String field : fields) {
                map.put(field, field);
            }
            return new Sorting(map, defaultField, defaultDirection);
        }

        String defaultSort() {
            return defaultField + "," + defaultDirection.name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * @throws ValidationFailedException 400 {@code VALIDATION_FAILED} naming each invalid parameter
     */
    public static Pageable parse(String page, String size, String sort, Sorting sorting) {
        Objects.requireNonNull(sorting, "sorting");
        Map<String, String> errors = new LinkedHashMap<>();

        int pageNumber = 0;
        if (page != null && !page.isBlank()) {
            Integer parsed = parseInt(page);
            if (parsed == null || parsed < 0) {
                errors.put("page", "must be a whole number of 0 or more");
            } else {
                pageNumber = parsed;
            }
        }

        int pageSize = DEFAULT_SIZE;
        if (size != null && !size.isBlank()) {
            Integer parsed = parseInt(size);
            if (parsed == null || parsed < 1 || parsed > MAX_SIZE) {
                errors.put("size", "must be a whole number from 1 to " + MAX_SIZE);
            } else {
                pageSize = parsed;
            }
        }

        Sort order = parseSort(sort == null || sort.isBlank() ? sorting.defaultSort() : sort, sorting);
        if (order == null) {
            errors.put("sort", "must be one of " + String.join(", ", sorted(sorting))
                + ", optionally followed by ,asc or ,desc");
        }

        if (!errors.isEmpty()) {
            throw new ValidationFailedException(errors);
        }
        return PageRequest.of(pageNumber, pageSize, order.and(Sort.by(Sort.Direction.ASC, TIE_BREAKER)));
    }

    private static Sort parseSort(String value, Sorting sorting) {
        String[] parts = value.trim().split(",", -1);
        if (parts.length > 2) {
            return null;
        }
        String property = sorting.fields().get(parts[0].trim());
        if (property == null) {
            return null;
        }
        Sort.Direction direction = Sort.Direction.ASC;
        if (parts.length == 2) {
            String dir = parts[1].trim().toLowerCase(Locale.ROOT);
            if (dir.equals("desc")) {
                direction = Sort.Direction.DESC;
            } else if (!dir.equals("asc")) {
                return null;
            }
        }
        return Sort.by(direction, property);
    }

    private static Integer parseInt(String value) {
        String trimmed = value.trim();
        if (!trimmed.matches("\\d{1,9}")) {
            return null;
        }
        return Integer.parseInt(trimmed);
    }

    private static List<String> sorted(Sorting sorting) {
        return sorting.fields().keySet().stream().sorted().toList();
    }
}
