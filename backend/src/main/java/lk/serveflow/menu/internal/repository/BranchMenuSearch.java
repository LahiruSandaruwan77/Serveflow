package lk.serveflow.menu.internal.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The paged branch menu of {@link BranchMenuItemRepository} (FR-024, FR-025, NFR-011). */
public interface BranchMenuSearch {

    /** Sort orders of the list; ties are always ordered by item id. */
    enum BranchMenuOrder {
        /** Category display order, item display order, name ignoring case, as the item list. */
        MENU,
        DISPLAY_ORDER_ASC, DISPLAY_ORDER_DESC,
        NAME_ASC, NAME_DESC,
        /** By the override when there is one, otherwise the base price. */
        EFFECTIVE_PRICE_ASC, EFFECTIVE_PRICE_DESC
    }

    /**
     * Filters for {@link #search}; {@code null} means no filter.
     *
     * @param available   {@code true} also matches items without a branch row (BR-006)
     * @param hasOverride whether the branch row has a {@code price_override}; no row has none
     * @param active      the item's own {@code is_active}
     * @param hasImage    whether the item has an image URL
     * @param namePattern built with {@link MenuItemSearch.ItemFilter#containsPattern}
     */
    record BranchMenuFilter(UUID categoryId, Boolean available, Boolean hasOverride, Boolean active, Boolean hasImage,
                            String namePattern) {

        public static BranchMenuFilter none() {
            return new BranchMenuFilter(null, null, null, null, null, null);
        }
    }

    /** One page of rows and the total count over all pages. */
    record BranchMenuPage(List<BranchMenuRow> rows, long total) {
    }

    /**
     * One page of every item of {@code restaurantId}, active or not, with the branch's override and
     * availability. Two statements whatever the page size: the count, and the page, which joins the items,
     * their categories and the branch's rows (a left join restricted to {@code branchId}).
     *
     * @param restaurantId the branch's own restaurant, from the tenancy module, never from a request
     * @param offset       first row, 0-based; past the end gives an empty page
     */
    BranchMenuPage search(UUID tenantId, UUID restaurantId, UUID branchId, BranchMenuFilter filter,
                          BranchMenuOrder order, long offset, int limit);

    /** The same row for one item of {@code restaurantId}, in one statement; empty if it is not one. */
    Optional<BranchMenuRow> findRow(UUID tenantId, UUID restaurantId, UUID branchId, UUID itemId);
}
