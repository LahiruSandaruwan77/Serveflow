package lk.serveflow.menu.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import lk.serveflow.shared.testsupport.StatementCounter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** {@code GET …/branches/{branchId}/menu-items} (FR-024, FR-025, BR-006, NFR-011, SRS 5.2, issue #35). */
class BranchMenuListTest extends MenuTestSupport {

    private UUID burgers;
    private UUID drinks;
    private UUID classic;
    private UUID bacon;
    private UUID avocado;
    private UUID cola;

    @BeforeEach
    void seedMenu() {
        // Drinks come first on the menu.
        drinks = insertCategory(tenantA, restaurantA, "Drinks", 1);
        burgers = insertCategory(tenantA, restaurantA, "Burgers", 2);
        classic = insertItem(tenantA, restaurantA, burgers, "Classic Smash", "1450.00", 2);
        bacon = insertItem(tenantA, restaurantA, burgers, "bacon Smash", "1950.00", 1);
        avocado = insertItem(tenantA, restaurantA, burgers, "Avocado", "1650.00", 1);
        cola = insertItem(tenantA, restaurantA, drinks, "Cola", "300.00", 1);
        UUID lime = insertItem(tenantA, restaurantA, drinks, "Lime 100% Juice", "350.00", 2);
        jdbc.update("update menu_items set is_active = false where id = ?", lime);
        jdbc.update("update menu_items set image_url = 'https://cdn.example.lk/avocado.jpg' where id = ?", avocado);

        // Branch A1: Classic Smash at 1600, Avocado at 1000 (cheaper than base), Cola sold out.
        insertBranchMenuItem(tenantA, restaurantA, branchA1, classic, "1600.00", true);
        insertBranchMenuItem(tenantA, restaurantA, branchA1, avocado, "1000.00", true);
        insertBranchMenuItem(tenantA, restaurantA, branchA1, cola, null, false);
        // Branch A2: bacon Smash sold out at 999; must never show at A1.
        insertBranchMenuItem(tenantA, restaurantA, branchA2, bacon, "999.00", false);

        // Other restaurant and other tenant: never listed.
        UUID pizzas = insertCategory(tenantA, restaurantA2, "Pizzas", 1);
        insertItem(tenantA, restaurantA2, pizzas, "Margherita", "2100.00", 1);
        UUID rice = insertCategory(tenantB, restaurantB, "Rice", 1);
        insertItem(tenantB, restaurantB, rice, "Kottu", "900.00", 1);
    }

    private JsonNode list(UUID branchId, String... params) throws Exception {
        var request = get(BRANCH_MENU, tenantA, branchId);
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        return json(perform(Persona.OWNER_A, request).andExpect(status().isOk()));
    }

    private JsonNode list(String... params) throws Exception {
        return list(branchA1, params);
    }

    private static List<String> itemNames(JsonNode page) {
        return names(page.get("items"));
    }

    private static Map<String, JsonNode> byName(JsonNode page) {
        Map<String, JsonNode> rows = new HashMap<>();
        page.get("items").values().forEach(row -> rows.put(row.get("name").asString(), row));
        return rows;
    }

    @Test
    void aBranchWithoutRowsListsEveryItemAvailableAtBasePrice_BR006() throws Exception {
        UUID branchA4 = insertBranch(tenantA, restaurantA, "A4 Galle", "A4");

        String body = perform(Persona.OWNER_A, get(BRANCH_MENU, tenantA, branchA4)).andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        JsonNode page = JSON.readTree(body);

        assertThat(itemNames(page)).containsExactly("Cola", "Lime 100% Juice", "Avocado", "bacon Smash",
            "Classic Smash");
        for (JsonNode row : page.get("items").values()) {
            assertThat(row.get("isAvailable").asBoolean()).isTrue();
            assertThat(row.get("priceOverride").isNull()).isTrue();
            assertThat(row.get("effectivePrice").decimalValue()).isEqualByComparingTo(row.get("basePrice").decimalValue());
        }
        JsonNode first = page.get("items").get(0);
        assertThat(first.propertyNames()).containsExactlyInAnyOrder("itemId", "name", "categoryId", "categoryName",
            "basePrice", "priceOverride", "effectivePrice", "isAvailable", "isActive", "imageUrl");
        assertThat(first.get("itemId").asString()).isEqualTo(cola.toString());
        assertThat(first.get("categoryId").asString()).isEqualTo(drinks.toString());
        assertThat(first.get("categoryName").asString()).isEqualTo("Drinks");
        // Exactly two decimals in the JSON (ADR-06).
        assertThat(body).contains("\"basePrice\":300.00,\"priceOverride\":null,\"effectivePrice\":300.00");
        assertThat(branchRowCount()).isEqualTo(4);   // reading never creates rows
    }

    @Test
    void overridesAndSoldOutRowsShowEffectivePriceAndAvailability_FR024_FR025() throws Exception {
        String body = perform(Persona.OWNER_A, get(BRANCH_MENU, tenantA, branchA1)).andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        Map<String, JsonNode> rows = byName(JSON.readTree(body));

        assertThat(body).contains("\"basePrice\":1450.00,\"priceOverride\":1600.00,\"effectivePrice\":1600.00");
        assertThat(rows.get("Avocado").get("effectivePrice").decimalValue()).isEqualByComparingTo("1000");
        assertThat(rows.get("Avocado").get("imageUrl").asString()).isEqualTo("https://cdn.example.lk/avocado.jpg");
        assertThat(rows.get("Cola").get("isAvailable").asBoolean()).isFalse();
        assertThat(rows.get("Cola").get("priceOverride").isNull()).isTrue();
        assertThat(rows.get("Cola").get("effectivePrice").decimalValue()).isEqualByComparingTo("300");
        // Inactive items are listed with their flag.
        assertThat(rows.get("Lime 100% Juice").get("isActive").asBoolean()).isFalse();
        assertThat(rows.get("Classic Smash").get("isActive").asBoolean()).isTrue();
    }

    @Test
    void anotherBranchesRowsNeverLeakIn() throws Exception {
        JsonNode bacon = byName(list()).get("bacon Smash");
        assertThat(bacon.get("isAvailable").asBoolean()).isTrue();
        assertThat(bacon.get("priceOverride").isNull()).isTrue();
        assertThat(bacon.get("effectivePrice").decimalValue()).isEqualByComparingTo("1950");

        JsonNode a2 = list(branchA2);
        assertThat(a2.get("totalElements").asLong()).isEqualTo(5);
        assertThat(byName(a2).get("bacon Smash").get("isAvailable").asBoolean()).isFalse();
        assertThat(byName(a2).get("Classic Smash").get("priceOverride").isNull()).isTrue();
        assertThat(itemNames(list("available", "false"))).containsExactly("Cola");
        assertThat(itemNames(list(branchA2, "available", "false"))).containsExactly("bacon Smash");
    }

    @Test
    void aBranchOfTheSecondRestaurantListsOnlyThatRestaurantsItems() throws Exception {
        assertThat(itemNames(list(branchA3))).containsExactly("Margherita");
    }

    @Test
    void filtersByEveryParameter() throws Exception {
        assertThat(itemNames(list("categoryId", drinks.toString()))).containsExactly("Cola", "Lime 100% Juice");
        assertThat(itemNames(list("available", "false"))).containsExactly("Cola");
        // A missing row counts as available.
        assertThat(itemNames(list("available", "TRUE"))).containsExactly("Lime 100% Juice", "Avocado", "bacon Smash",
            "Classic Smash");
        assertThat(itemNames(list("hasOverride", "true"))).containsExactly("Avocado", "Classic Smash");
        assertThat(itemNames(list("hasOverride", "false"))).containsExactly("Cola", "Lime 100% Juice", "bacon Smash");
        assertThat(itemNames(list("active", "false"))).containsExactly("Lime 100% Juice");
        assertThat(itemNames(list("active", "true"))).hasSize(4);
        assertThat(itemNames(list("hasImage", "true"))).containsExactly("Avocado");
        assertThat(itemNames(list("hasImage", "false"))).hasSize(4);
        assertThat(itemNames(list("q", "  SMASH "))).containsExactly("bacon Smash", "Classic Smash");
        assertThat(itemNames(list("q", "   "))).hasSize(5);   // blank is ignored
        assertThat(itemNames(list("q", "smash", "hasOverride", "true", "available", "true",
            "categoryId", burgers.toString(), "active", "true"))).containsExactly("Classic Smash");
        // Another restaurant's or an unknown category simply matches nothing.
        UUID pizzas = jdbc.queryForObject("select id from menu_categories where name = 'Pizzas'", UUID.class);
        JsonNode none = list("categoryId", pizzas.toString());
        assertThat(none.get("items").isEmpty()).isTrue();
        assertThat(none.get("totalElements").asLong()).isZero();
        assertThat(list("categoryId", UUID.randomUUID().toString()).get("totalElements").asLong()).isZero();
    }

    @Test
    void qMatchesWildcardsLiterally() throws Exception {
        insertItem(tenantA, restaurantA, burgers, "Half_Price", "100.00", 9);
        insertItem(tenantA, restaurantA, burgers, "HalfXPrice", "100.00", 9);

        assertThat(itemNames(list("q", "100%"))).containsExactly("Lime 100% Juice");
        assertThat(itemNames(list("q", "%"))).containsExactly("Lime 100% Juice");
        assertThat(itemNames(list("q", "_"))).containsExactly("Half_Price");
        assertThat(itemNames(list("q", "half_"))).containsExactly("Half_Price");
    }

    @Test
    void sortsByEveryWhitelistedFieldWithTiesById() throws Exception {
        assertThat(itemNames(list("sort", "name"))).containsExactly("Avocado", "bacon Smash", "Classic Smash", "Cola",
            "Lime 100% Juice");
        assertThat(itemNames(list("sort", "name,desc")).get(0)).isEqualTo("Lime 100% Juice");
        // Effective prices at A1: Cola 300, Lime 350, Avocado 1000, Classic 1600, bacon 1950.
        assertThat(itemNames(list("sort", "effectivePrice"))).containsExactly("Cola", "Lime 100% Juice", "Avocado",
            "Classic Smash", "bacon Smash");
        assertThat(itemNames(list("sort", "effectivePrice,desc"))).containsExactly("bacon Smash", "Classic Smash",
            "Avocado", "Lime 100% Juice", "Cola");
        // Equal effective prices are ordered by id.
        jdbc.update("update branch_menu_items set price_override = 1950.00 where menu_item_id = ? and branch_id = ?",
            classic, branchA1);
        List<String> byPrice = itemNames(list("sort", "effectivePrice,desc"));
        List<String> tied = jdbc.queryForList("select name from menu_items where id in (?, ?) order by id", String.class,
            classic, bacon);
        assertThat(byPrice.subList(0, 2)).containsExactlyElementsOf(tied);

        List<String> byOrder = itemNames(list("sort", "displayOrder"));
        List<String> ones = jdbc.queryForList("select name from menu_items where restaurant_id = ? "
            + "and display_order = 1 order by id", String.class, restaurantA);
        assertThat(byOrder.subList(0, 3)).containsExactlyElementsOf(ones);
        assertThat(itemNames(list("sort", "displayOrder,desc")).subList(0, 2))
            .containsExactlyInAnyOrder("Classic Smash", "Lime 100% Juice");
        // Default: the menu order.
        assertThat(itemNames(list())).containsExactly("Cola", "Lime 100% Juice", "Avocado", "bacon Smash",
            "Classic Smash");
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
        assertThat(list("hasOverride", "true", "size", "1").get("totalElements").asLong()).isEqualTo(2);
    }

    @Test
    void invalidParametersAre400_SRS52() throws Exception {
        perform(Persona.OWNER_A, get(BRANCH_MENU, tenantA, branchA1)
                .param("categoryId", "burgers").param("available", "yes").param("hasOverride", "1")
                .param("active", "no").param("hasImage", "maybe").param("q", "x".repeat(101))
                .param("page", "-1").param("size", "101").param("sort", "price"))
            .andExpect(problem(400, VALIDATION_FAILED))
            .andExpect(jsonPath("$.errors.categoryId").exists())
            .andExpect(jsonPath("$.errors.available").exists())
            .andExpect(jsonPath("$.errors.hasOverride").exists())
            .andExpect(jsonPath("$.errors.active").exists())
            .andExpect(jsonPath("$.errors.hasImage").exists())
            .andExpect(jsonPath("$.errors.q").exists())
            .andExpect(jsonPath("$.errors.page").exists())
            .andExpect(jsonPath("$.errors.size").exists())
            .andExpect(jsonPath("$.errors.sort").exists());
        for (String[] param : List.of(new String[] {"size", "0"}, new String[] {"page", "x"},
                new String[] {"sort", "name,up"}, new String[] {"sort", "basePrice"}, new String[] {"sort", "id"},
                new String[] {"sort", "priceOverride"})) {
            perform(Persona.OWNER_A, get(BRANCH_MENU, tenantA, branchA1).param(param[0], param[1]))
                .andExpect(problem(400, VALIDATION_FAILED))
                .andExpect(jsonPath("$.errors." + param[0]).exists());
        }
        assertThat(itemNames(list("q", "x".repeat(100)))).isEmpty();
    }

    /** NFR-011: one count and one joined page query, however many items and branch rows there are. */
    @Test
    void queryCountDoesNotGrowWithTheNumberOfItems_NFR011() throws Exception {
        jdbc.update("delete from branch_menu_items");
        jdbc.update("delete from menu_items");
        for (int i = 0; i < 3; i++) {
            itemWithRow(i);
        }
        token(Persona.OWNER_A);
        list("size", "100");   // warm-up

        StatementCounter.reset();
        JsonNode three = list("size", "100");
        int withThree = StatementCounter.count();
        assertThat(three.get("totalElements").asLong()).isEqualTo(3);

        for (int i = 3; i < 30; i++) {
            itemWithRow(i);
        }
        StatementCounter.reset();
        JsonNode thirty = list("size", "100");
        int withThirty = StatementCounter.count();

        assertThat(thirty.get("totalElements").asLong()).isEqualTo(30);
        assertThat(thirty.get("items").values().stream().filter(row -> !row.get("isAvailable").asBoolean()).count())
            .isEqualTo(10);
        assertThat(withThirty).isEqualTo(withThree).isPositive().isLessThanOrEqualTo(6);
    }

    /** Every third item has a sold-out row at A1, every other one an override at A2. */
    private void itemWithRow(int i) {
        UUID itemId = insertItem(tenantA, restaurantA, i % 2 == 0 ? burgers : drinks, "Item " + i, "100.00", i);
        if (i % 3 == 0) {
            insertBranchMenuItem(tenantA, restaurantA, branchA1, itemId, "120.00", false);
        }
        if (i % 2 == 0) {
            insertBranchMenuItem(tenantA, restaurantA, branchA2, itemId, "90.00", true);
        }
    }
}
