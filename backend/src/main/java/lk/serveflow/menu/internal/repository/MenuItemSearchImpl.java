package lk.serveflow.menu.internal.repository;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import lk.serveflow.menu.internal.model.MenuItem;

/**
 * JPQL for {@link MenuItemSearch}. The query text is assembled only from the constants below (the
 * {@code ORDER BY} clause is picked from a fixed map, and a filter adds its fixed condition); every
 * value from the request is a bound parameter (NFR-007).
 */
class MenuItemSearchImpl implements MenuItemSearch {

    private static final Map<ItemOrder, String> ORDER_BY = new EnumMap<>(ItemOrder.class);

    static {
        ORDER_BY.put(ItemOrder.MENU, "c.displayOrder, i.displayOrder, lower(i.name), i.id");
        ORDER_BY.put(ItemOrder.DISPLAY_ORDER_ASC, "i.displayOrder asc, i.id");
        ORDER_BY.put(ItemOrder.DISPLAY_ORDER_DESC, "i.displayOrder desc, i.id");
        ORDER_BY.put(ItemOrder.NAME_ASC, "lower(i.name) asc, i.id");
        ORDER_BY.put(ItemOrder.NAME_DESC, "lower(i.name) desc, i.id");
        ORDER_BY.put(ItemOrder.BASE_PRICE_ASC, "i.basePrice asc, i.id");
        ORDER_BY.put(ItemOrder.BASE_PRICE_DESC, "i.basePrice desc, i.id");
        ORDER_BY.put(ItemOrder.UPDATED_AT_ASC, "i.updatedAt asc, i.id");
        ORDER_BY.put(ItemOrder.UPDATED_AT_DESC, "i.updatedAt desc, i.id");
    }

    private final EntityManager em;

    MenuItemSearchImpl(EntityManager em) {
        this.em = em;
    }

    @Override
    public ItemPage search(UUID tenantId, UUID restaurantId, ItemFilter filter, ItemOrder order, long offset,
                           int limit) {
        StringBuilder where = new StringBuilder("i.tenantId = :tenantId and i.restaurantId = :restaurantId");
        if (filter.categoryId() != null) {
            where.append(" and i.categoryId = :categoryId");
        }
        if (filter.active() != null) {
            where.append(" and i.active = :active");
        }
        if (filter.namePattern() != null) {
            where.append(" and lower(i.name) like :namePattern escape '!'");
        }

        TypedQuery<Long> count = em.createQuery("select count(i) from MenuItem i where " + where, Long.class);
        bind(count, tenantId, restaurantId, filter);
        long total = count.getSingleResult();
        if (total == 0 || offset >= total || offset > Integer.MAX_VALUE) {
            return new ItemPage(List.of(), total);
        }

        // The category join only orders by its display order; it never filters (same restaurant, BR-005).
        TypedQuery<MenuItem> page = em.createQuery("select i from MenuItem i join MenuCategory c"
            + " on c.id = i.categoryId and c.restaurantId = i.restaurantId where " + where
            + " order by " + ORDER_BY.get(order), MenuItem.class);
        bind(page, tenantId, restaurantId, filter);
        page.setFirstResult((int) offset);
        page.setMaxResults(limit);
        return new ItemPage(page.getResultList(), total);
    }

    private static void bind(TypedQuery<?> query, UUID tenantId, UUID restaurantId, ItemFilter filter) {
        query.setParameter("tenantId", tenantId);
        query.setParameter("restaurantId", restaurantId);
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
