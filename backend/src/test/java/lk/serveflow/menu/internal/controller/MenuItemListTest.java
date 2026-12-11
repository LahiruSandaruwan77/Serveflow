package lk.serveflow.menu.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import lk.serveflow.shared.testsupport.StatementCounter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** {@code GET …/items} (FR-023, NFR-011, SRS 5.2, issue #33). */
class MenuItemListTest extends MenuTestSupport {

    private UUID burgers;
    private UUID drinks;

    @BeforeEach
    void seedMenu() {
        // Drinks come first on the menu.
        drinks = insertCategory(tenantA, restaurantA, "Drinks", 1);
        burgers = insertCategory(tenantA, restaurantA, "Burgers", 2);
        insertItem(tenantA, restaurantA, burgers, "Classic Smash", "1450.00", 2);
        insertItem(tenantA, restaurantA, burgers, "bacon Smash", "1950.00", 1);
        insertItem(tenantA, restaurantA, burgers, "Avocado", "1650.00", 1);
        insertItem(tenantA, restaurantA, drinks, "Cola", "300.00", 1);
        UUID lime = insertItem(tenantA, restaurantA, drinks, "Lime 100% Juice", "350.00", 2);
        jdbc.update("update menu_items set is_active = false where id = ?", lime);
        // Other restaurant and other tenant: never listed.
        UUID pizzas = insertCategory(tenantA, restaurantA2, "Pizzas", 1);
        insertItem(tenantA, restaurantA2, pizzas, "Margherita", "2100.00", 1);
        UUID rice = insertCategory(tenantB, restaurantB, "Rice", 1);
        insertItem(tenantB, restaurantB, rice, "Kottu", "900.00", 1);
    }

    private JsonNode list(String... params) throws Exception {
        var request = get(ITEMS, tenantA, restaurantA);
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        return json(perform(Persona.OWNER_A, request).andExpect(status().isOk()));
    }

    private static List<String> itemNames(JsonNode page) {
        return names(page.get("items"));
    }

    @Test
    void defaultOrderIsCategoryOrderThenItemOrderThenNameAndIncludesInactive() throws Exception {
        JsonNode page = list();
        assertThat(itemNames(page)).containsExactly("Cola", "Lime 100% Juice", "Avocado", "bacon Smash",
            "Classic Smash");
        assertThat(page.get("totalElements").asLong()).isEqualTo(5);
        assertThat(page.get("totalPages").asInt()).isEqualTo(1);
        assertThat(page.get("page").asInt()).isZero();
        assertThat(page.get("size").asInt()).isEqualTo(20);
        JsonNode cola = page.get("items").get(0);
        assertThat(cola.propertyNames()).containsExactlyInAnyOrder("id", "categoryId", "name", "description",
            "basePrice", "imageUrl", "displayOrder", "isActive", "updatedAt", "modifierGroups");
        assertThat(page.get("items").get(1).get("isActive").asBoolean()).isFalse();
    }

    @Test
    void filtersByCategoryActiveAndName() throws Exception {
        assertThat(itemNames(list("categoryId", drinks.toString()))).containsExactly("Cola", "Lime 100% Juice");
        assertThat(itemNames(list("active", "false"))).containsExactly("Lime 100% Juice");
        assertThat(itemNames(list("active", "TRUE"))).hasSize(4);
        assertThat(itemNames(list("q", "  SMASH "))).containsExactly("bacon Smash", "Classic Smash");
        assertThat(itemNames(list("q", "smash", "categoryId", burgers.toString(), "active", "true")))
            .containsExactly("bacon Smash", "Classic Smash");
        assertThat(itemNames(list("q", "   "))).hasSize(5);   // blank is ignored
        // Another restaurant's or tenant's category, or an unknown one, simply matches nothing.
        UUID pizzas = jdbc.queryForObject("select id from menu_categories where name = 'Pizzas'", UUID.class);
        JsonNode none = list("categoryId", pizzas.toString());
        assertThat(none.get("items").isEmpty()).isTrue();
        assertThat(none.get("totalElements").asLong()).isZero();
        assertThat(none.get("totalPages").asInt()).isZero();
        assertThat(list("categoryId", UUID.randomUUID().toString()).get("totalElements").asLong()).isZero();
    }

    @Test
    void qMatchesWildcardsAndBackslashLiterally() throws Exception {
        insertItem(tenantA, restaurantA, burgers, "Half_Price", "100.00", 9);
        insertItem(tenantA, restaurantA, burgers, "HalfXPrice", "100.00", 9);
        insertItem(tenantA, restaurantA, burgers, "Back\\slash", "100.00", 9);
        insertItem(tenantA, restaurantA, burgers, "Wow!", "100.00", 9);

        assertThat(itemNames(list("q", "100%"))).containsExactly("Lime 100% Juice");
        assertThat(itemNames(list("q", "%"))).containsExactly("Lime 100% Juice");
        assertThat(itemNames(list("q", "half_"))).containsExactly("Half_Price");
        assertThat(itemNames(list("q", "_"))).containsExactly("Half_Price");
        assertThat(itemNames(list("q", "K\\S"))).containsExactly("Back\\slash");
        assertThat(itemNames(list("q", "w!"))).containsExactly("Wow!");
    }

    @Test
    void sortsByEveryWhitelistedFieldWithTiesById() throws Exception {
        assertThat(itemNames(list("sort", "name"))).containsExactly("Avocado", "bacon Smash", "Classic Smash", "Cola",
            "Lime 100% Juice");
        assertThat(itemNames(list("sort", "name,desc")).get(0)).isEqualTo("Lime 100% Juice");
        assertThat(itemNames(list("sort", "basePrice,asc"))).containsExactly("Cola", "Lime 100% Juice",
            "Classic Smash", "Avocado", "bacon Smash");
        assertThat(itemNames(list("sort", "basePrice,desc")).get(0)).isEqualTo("bacon Smash");

        // displayOrder is the item's own order; equal orders by id.
        List<String> byOrder = itemNames(list("sort", "displayOrder"));
        assertThat(byOrder.subList(0, 3)).containsExactlyInAnyOrder("bacon Smash", "Avocado", "Cola");
        assertThat(byOrder.subList(3, 5)).containsExactlyInAnyOrder("Classic Smash", "Lime 100% Juice");
        List<String> ones = jdbc.queryForList("select name from menu_items where restaurant_id = ? "
            + "and display_order = 1 order by id", String.class, restaurantA);
        assertThat(byOrder.subList(0, 3)).containsExactlyElementsOf(ones);
        assertThat(itemNames(list("sort", "displayOrder,desc")).subList(0, 2))
            .containsExactlyInAnyOrder("Classic Smash", "Lime 100% Juice");

        jdbc.update("update menu_items set updated_at = ? where name = 'Avocado'",
            Timestamp.from(Instant.parse("2020-01-01T00:00:00Z")));
        jdbc.update("update menu_items set updated_at = ? where name = 'Cola'",
            Timestamp.from(Instant.parse("2030-01-01T00:00:00Z")));
        assertThat(itemNames(list("sort", "updatedAt")).get(0)).isEqualTo("Avocado");
        assertThat(itemNames(list("sort", "updatedAt,desc")).get(0)).isEqualTo("Cola");
    }

    @Test
    void pagesHaveStableBoundariesAndTotals_SRS52() throws Exception {
        List<String> all = itemNames(list("size", "100"));
        JsonNode first = list("size", "2");
        JsonNode third = list("size", "2", "page", "2");
        JsonNode beyond = list("size", "2", "page", "9");

        assertThat(itemNames(first)).containsExactlyElementsOf(all.subList(0, 2));
        assertThat(itemNames(list("size", "2", "page", "1"))).containsExactlyElementsOf(all.subList(2, 4));
        assertThat(itemNames(third)).containsExactlyElementsOf(all.subList(4, 5));
        assertThat(itemNames(beyond)).isEmpty();
        for (JsonNode page : List.of(first, third, beyond)) {
            assertThat(page.get("totalElements").asLong()).isEqualTo(5);
            assertThat(page.get("totalPages").asInt()).isEqualTo(3);
            assertThat(page.get("size").asInt()).isEqualTo(2);
        }
        assertThat(beyond.get("page").asInt()).isEqualTo(9);
        assertThat(list("page", "999999999").get("items").isEmpty()).isTrue();
    }

    @Test
    void invalidParametersAre400_SRS52() throws Exception {
        perform(Persona.OWNER_A, get(ITEMS, tenantA, restaurantA)
                .param("categoryId", "burgers").param("active", "yes").param("q", "x".repeat(101))
                .param("page", "-1").param("size", "101").param("sort", "price"))
            .andExpect(problem(400, VALIDATION_FAILED))
            .andExpect(jsonPath("$.errors.categoryId").exists())
            .andExpect(jsonPath("$.errors.active").exists())
            .andExpect(jsonPath("$.errors.q").exists())
            .andExpect(jsonPath("$.errors.page").exists())
            .andExpect(jsonPath("$.errors.size").exists())
            .andExpect(jsonPath("$.errors.sort").exists());
        for (String[] param : List.of(new String[] {"size", "0"}, new String[] {"page", "x"},
                new String[] {"sort", "name,up"}, new String[] {"sort", "id"}, new String[] {"sort", "categoryId"},
                new String[] {"sort", "name,asc,x"})) {
            perform(Persona.OWNER_A, get(ITEMS, tenantA, restaurantA).param(param[0], param[1]))
                .andExpect(problem(400, VALIDATION_FAILED))
                .andExpect(jsonPath("$.errors." + param[0]).exists());
        }
        assertThat(itemNames(list("q", "x".repeat(100)))).isEmpty();
    }

    /**
     * NFR-011: the number of SQL statements does not depend on the number of items, also with modifier
     * groups attached to every item (one batched query for the whole page, FR-078).
     */
    @Test
    void queryCountDoesNotGrowWithTheNumberOfItems_NFR011() throws Exception {
        jdbc.update("delete from menu_items");
        UUID size = insertGroup(tenantA, restaurantA, "Size", 0, 1);
        UUID sauces = insertGroup(tenantA, restaurantA, "Sauces", 0, 2);
        for (int i = 0; i < 3; i++) {
            itemWithGroups(i, size, sauces);
        }
        token(Persona.OWNER_A);
        list("size", "100");   // warm-up

        StatementCounter.reset();
        JsonNode three = list("size", "100");
        int withThree = StatementCounter.count();
        assertThat(three.get("totalElements").asLong()).isEqualTo(3);

        for (int i = 3; i < 30; i++) {
            itemWithGroups(i, size, sauces);
        }
        StatementCounter.reset();
        JsonNode thirty = list("size", "100");
        int withThirty = StatementCounter.count();

        assertThat(thirty.get("totalElements").asLong()).isEqualTo(30);
        for (JsonNode item : thirty.get("items").values()) {
            assertThat(names(item.get("modifierGroups"))).containsExactly("Sauces", "Size");
        }
        assertThat(withThirty).isEqualTo(withThree).isPositive().isLessThanOrEqualTo(8);
    }

    private void itemWithGroups(int i, UUID size, UUID sauces) {
        UUID itemId = insertItem(tenantA, restaurantA, i % 2 == 0 ? burgers : drinks, "Item " + i, "100.00", i);
        attach(tenantA, restaurantA, itemId, sauces, 1);
        attach(tenantA, restaurantA, itemId, size, 2);
    }

    @Test
    void itemsWithoutGroupsHaveAnEmptyListAndGroupsOfOtherItemsNeverLeakIn() throws Exception {
        UUID size = insertGroup(tenantA, restaurantA, "Size", 0, 1);
        UUID cola = jdbc.queryForObject("select id from menu_items where name = 'Cola'", UUID.class);
        attach(tenantA, restaurantA, cola, size, 1);
        // Another restaurant's item with its own group.
        UUID margherita = jdbc.queryForObject("select id from menu_items where name = 'Margherita'", UUID.class);
        attach(tenantA, restaurantA2, margherita, insertGroup(tenantA, restaurantA2, "Crust", 0, 1), 1);

        JsonNode page = list();

        for (JsonNode item : page.get("items").values()) {
            List<String> groups = names(item.get("modifierGroups"));
            assertThat(groups).isEqualTo(item.get("name").asString().equals("Cola") ? List.of("Size") : List.of());
        }
    }
}
