package lk.serveflow.menu.internal.repository;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

/**
 * JPQL for {@link BranchMenuSearch}, in the style of {@code MenuItemSearchImpl}. The query text is
 * assembled only from the constants below (the {@code ORDER BY} clause is picked from a fixed map, and a
 * filter adds its fixed condition); every value from the request is a bound parameter (NFR-007).
 *
 * <p>The branch rows are left-joined with the branch id and tenant in the {@code ON} clause, so an item
 * without a row stays in the result (BR-006) and another branch's rows never match.
 */
class BranchMenuSearchImpl implements BranchMenuSearch {

    private static final String SELECT = "select new lk.serveflow.menu.internal.repository.BranchMenuRow("
        + "i.id, i.name, i.categoryId, c.name, i.basePrice, r.priceOverride, r.available, i.active, i.imageUrl)";
    private static final String CATEGORY_JOIN =
        " join MenuCategory c on c.id = i.categoryId and c.restaurantId = i.restaurantId";
    private static final String BRANCH_JOIN = " left join BranchMenuItem r on r.menuItemId = i.id"
        + " and r.restaurantId = i.restaurantId and r.branchId = :branchId and r.tenantId = :tenantId";
    private static final String SCOPE = "i.tenantId = :tenantId and i.restaurantId = :restaurantId";

    private static final Map<BranchMenuOrder, String> ORDER_BY = new EnumMap<>(BranchMenuOrder.class);

    static {
        ORDER_BY.put(BranchMenuOrder.MENU, "c.displayOrder, i.displayOrder, lower(i.name), i.id");
        ORDER_BY.put(BranchMenuOrder.DISPLAY_ORDER_ASC, "i.displayOrder asc, i.id");
        ORDER_BY.put(BranchMenuOrder.DISPLAY_ORDER_DESC, "i.displayOrder desc, i.id");
        ORDER_BY.put(BranchMenuOrder.NAME_ASC, "lower(i.name) asc, i.id");
        ORDER_BY.put(BranchMenuOrder.NAME_DESC, "lower(i.name) desc, i.id");
        ORDER_BY.put(BranchMenuOrder.EFFECTIVE_PRICE_ASC, "coalesce(r.priceOverride, i.basePrice) asc, i.id");
        ORDER_BY.put(BranchMenuOrder.EFFECTIVE_PRICE_DESC, "coalesce(r.priceOverride, i.basePrice) desc, i.id");
    }

    private final EntityManager em;

    BranchMenuSearchImpl(EntityManager em) {
        this.em = em;
    }

    @Override
    public BranchMenuPage search(UUID tenantId, UUID restaurantId, UUID branchId, BranchMenuFilter filter,
                                 BranchMenuOrder order, long offset, int limit) {
        StringBuilder where = new StringBuilder(SCOPE);
        if (filter.categoryId() != null) {
            where.append(" and i.categoryId = :categoryId");
        }
        if (filter.available() != null) {
            where.append(filter.available() ? " and (r.id is null or r.available = true)" : " and r.available = false");
        }
        if (filter.hasOverride() != null) {
            where.append(filter.hasOverride() ? " and r.priceOverride is not null" : " and r.priceOverride is null");
        }
        if (filter.active() != null) {
            where.append(" and i.active = :active");
        }
        if (filter.hasImage() != null) {
            where.append(filter.hasImage() ? " and i.imageUrl is not null" : " and i.imageUrl is null");
        }
        if (filter.namePattern() != null) {
            where.append(" and lower(i.name) like :namePattern escape '!'");
        }

        TypedQuery<Long> count = em.createQuery("select count(i) from MenuItem i" + BRANCH_JOIN + " where " + where,
            Long.class);
        bind(count, tenantId, restaurantId, branchId, filter);
        long total = count.getSingleResult();
        if (total == 0 || offset >= total || offset > Integer.MAX_VALUE) {
            return new BranchMenuPage(List.of(), total);
        }

        TypedQuery<BranchMenuRow> page = em.createQuery(SELECT + " from MenuItem i" + CATEGORY_JOIN + BRANCH_JOIN
            + " where " + where + " order by " + ORDER_BY.get(order), BranchMenuRow.class);
        bind(page, tenantId, restaurantId, branchId, filter);
        page.setFirstResult((int) offset);
        page.setMaxResults(limit);
        return new BranchMenuPage(page.getResultList(), total);
    }

    @Override
    public Optional<BranchMenuRow> findRow(UUID tenantId, UUID restaurantId, UUID branchId, UUID itemId) {
        TypedQuery<BranchMenuRow> query = em.createQuery(SELECT + " from MenuItem i" + CATEGORY_JOIN + BRANCH_JOIN
            + " where " + SCOPE + " and i.id = :itemId", BranchMenuRow.class);
        bind(query, tenantId, restaurantId, branchId, BranchMenuFilter.none());
        query.setParameter("itemId", itemId);
        return query.getResultList().stream().findFirst();
    }

    private static void bind(TypedQuery<?> query, UUID tenantId, UUID restaurantId, UUID branchId,
                             BranchMenuFilter filter) {
        query.setParameter("tenantId", tenantId);
        query.setParameter("restaurantId", restaurantId);
        query.setParameter("branchId", branchId);
        if (filter.categoryId() != null) {
            query.setParameter("categoryId", filter.categoryId());
        }
        if (filter.active() != null) {
            query.setParameter("active", filter.active());
        }
        if (filter.namePattern() != null) {
            query.setParameter("namePattern", filter.namePattern());
        }
    }
}
