package lk.serveflow.shared.web;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import org.springframework.data.domain.Page;

/**
 * One page of a list endpoint (SRS 5.2: paginated with {@code page}, {@code size}, {@code sort},
 * with total counts). Request parameters are parsed by {@link PageParams}.
 *
 * @param items         the items of this page, possibly empty
 * @param page          0-based page number
 * @param size          the requested page size
 * @param totalElements number of items on all pages
 * @param totalPages    number of pages; 0 when there are no items
 */
public record PageResponse<T>(List<T> items, int page, int size, long totalElements, int totalPages) {

    public PageResponse {
        items = List.copyOf(Objects.requireNonNull(items, "items"));
    }

    /** Maps every element of {@code page} with {@code mapper}. */
    public static <E, T> PageResponse<T> of(Page<E> page, Function<? super E, ? extends T> mapper) {
        List<T> items = page.getContent().stream().<T>map(mapper).toList();
        return new PageResponse<>(items, page.getNumber(), page.getSize(), page.getTotalElements(),
            page.getTotalPages());
    }
}
