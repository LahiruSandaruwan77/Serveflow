package lk.serveflow.menu.internal.repository;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import lk.serveflow.menu.internal.model.MenuItem;

/** The paged item list of {@link MenuItemRepository} (FR-023, NFR-011). */
public interface MenuItemSearch {

    /** Sort orders of the list; ties are always ordered by id. */
    enum ItemOrder {
        /** Category display order, item display order, name ignoring case. */
        MENU,
        DISPLAY_ORDER_ASC, DISPLAY_ORDER_DESC,
        NAME_ASC, NAME_DESC,
        BASE_PRICE_ASC, BASE_PRICE_DESC,
        UPDATED_AT_ASC, UPDATED_AT_DESC
    }

    /**
     * Filters for {@link #search}; {@code null} means no filter.
     *
     * @param namePattern a {@code LIKE} pattern for the lower-cased name, with {@code !} as the escape
     *                    character; build it with {@link #containsPattern}
     */
    record ItemFilter(UUID categoryId, Boolean active, String namePattern) {

        /**
         * A case-insensitive "contains" pattern for {@code text}, in which {@code %}, {@code _}, {@code \}
         * and the escape character {@code !} match literally.
         */
        public static String containsPattern(String text) {
            StringBuilder pattern = new StringBuilder("%");
            for (char c : text.toLowerCase(Locale.ROOT).toCharArray()) {
                if (c == '!' || c == '%' || c == '_') {
                    pattern.append('!');
                }
                pattern.append(c);
            }
            return pattern.append('%').toString();
        }
    }

    /** One page of items and the total count over all pages. */
    record ItemPage(List<MenuItem> items, long total) {
    }

    /**
     * One page of the restaurant's items, inactive ones included. Two statements whatever the page
     * size: the page and the count.
     *
     * @param offset first row, 0-based; past the end gives an empty page
     */
    ItemPage search(UUID tenantId, UUID restaurantId, ItemFilter filter, ItemOrder order, long offset, int limit);
}
