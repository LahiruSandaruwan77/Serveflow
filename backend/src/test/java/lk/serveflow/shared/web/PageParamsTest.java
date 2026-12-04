package lk.serveflow.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;

import lk.serveflow.shared.exception.ValidationFailedException;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** {@link PageParams} and {@link PageResponse} (SRS 5.2 paging, issue #31). */
class PageParamsTest {

    private static final PageParams.Sorting SORTING = new PageParams.Sorting(
        Map.of("createdAt", "created_at", "email", "email"), "createdAt", Sort.Direction.DESC);

    private static Map<String, String> errors(String page, String size, String sort) {
        try {
            PageParams.parse(page, size, sort, SORTING);
        } catch (ValidationFailedException ex) {
            assertThat(ex.getCode()).isEqualTo("VALIDATION_FAILED");
            assertThat(ex.getStatus().value()).isEqualTo(400);
            return ex.getErrors();
        }
        throw new AssertionError("Expected VALIDATION_FAILED");
    }

    @Test
    void defaultsAreFirstPageOf20ByDefaultSortThenId() {
        Pageable pageable = PageParams.parse(null, " ", "", SORTING);
        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(PageParams.DEFAULT_SIZE).isEqualTo(20);
        assertThat(pageable.getSort()).containsExactly(Sort.Order.desc("created_at"), Sort.Order.asc("id"));
    }

    @Test
    void parsesPageSizeAndSortMappingApiNamesToProperties() {
        Pageable pageable = PageParams.parse("3", "100", " email , DESC ", SORTING);
        assertThat(pageable.getPageNumber()).isEqualTo(3);
        assertThat(pageable.getPageSize()).isEqualTo(100);
        assertThat(pageable.getSort()).containsExactly(Sort.Order.desc("email"), Sort.Order.asc("id"));

        assertThat(PageParams.parse("0", "1", "email", SORTING).getSort())
            .containsExactly(Sort.Order.asc("email"), Sort.Order.asc("id"));
        assertThat(PageParams.parse(null, null, "createdAt,asc", SORTING).getSort())
            .containsExactly(Sort.Order.asc("created_at"), Sort.Order.asc("id"));
    }

    @Test
    void rejectsBadValuesNamingEachParameter() {
        assertThat(errors("-1", "0", "password")).containsOnlyKeys("page", "size", "sort");
        assertThat(errors("abc", null, null)).containsOnlyKeys("page");
        assertThat(errors("1.0", null, null)).containsOnlyKeys("page");
        assertThat(errors("9999999999", null, null)).containsOnlyKeys("page");
        assertThat(errors(null, "101", null)).containsOnlyKeys("size");
        assertThat(errors(null, "-5", null)).containsOnlyKeys("size");
        for (String sort : List.of("created_at", "id", "EMAIL", "email,", "email,up", "email,asc,id", ",asc")) {
            assertThat(errors(null, null, sort)).as(sort).containsOnlyKeys("sort");
        }
        assertThat(errors(null, null, "nope").get("sort"))
            .isEqualTo("must be one of createdAt, email, optionally followed by ,asc or ,desc");
    }

    @Test
    void sortingNeedsASortableDefault() {
        assertThatThrownBy(() -> PageParams.Sorting.of("name", Sort.Direction.ASC, "email"))
            .isInstanceOf(IllegalArgumentException.class);
        assertThat(PageParams.Sorting.of("email", Sort.Direction.ASC, "email", "name").fields())
            .containsEntry("email", "email").containsEntry("name", "name");
    }

    @Test
    void pageResponseMapsTheItemsAndCounts() {
        PageResponse<String> response = PageResponse.of(
            new PageImpl<>(List.of(1, 2), PageRequest.of(1, 2), 5), n -> "item" + n);

        assertThat(response.items()).containsExactly("item1", "item2");
        assertThat(response.page()).isEqualTo(1);
        assertThat(response.size()).isEqualTo(2);
        assertThat(response.totalElements()).isEqualTo(5);
        assertThat(response.totalPages()).isEqualTo(3);

        PageResponse<String> empty = PageResponse.of(new PageImpl<Integer>(List.of(), PageRequest.of(0, 20), 0),
            n -> "x");
        assertThat(empty.items()).isEmpty();
        assertThat(empty.totalPages()).isZero();
    }
}
