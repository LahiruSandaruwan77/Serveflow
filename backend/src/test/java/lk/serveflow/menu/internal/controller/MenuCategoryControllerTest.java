package lk.serveflow.menu.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** Menu categories: create, edit and reorder (FR-020, FR-021, BR-005, ADR-12, SRS 5.2, issue #33). */
class MenuCategoryControllerTest extends MenuTestSupport {

    @Test
    void createAppendsWithDefaults_FR020() throws Exception {
        JsonNode first = json(createCategory(Persona.OWNER_A, restaurantA, body("name", "  Burgers  "))
            .andExpect(status().isCreated()));
        assertThat(first.propertyNames()).containsExactlyInAnyOrder("id", "name", "displayOrder", "isActive");
        assertThat(first.get("name").asString()).isEqualTo("Burgers");
        assertThat(first.get("displayOrder").asInt()).isEqualTo(1);
        assertThat(first.get("isActive").asBoolean()).isTrue();

        JsonNode second = json(createCategory(Persona.MANAGER_A1, restaurantA, body("name", "Drinks", "isActive", false))
            .andExpect(status().isCreated()));
        assertThat(second.get("displayOrder").asInt()).isEqualTo(2);
        assertThat(second.get("isActive").asBoolean()).isFalse();

        // Each restaurant has its own order.
        assertThat(json(createCategory(Persona.OWNER_A, restaurantA2, body("name", "Pizzas"))
            .andExpect(status().isCreated())).get("displayOrder").asInt()).isEqualTo(1);

        Object[] row = jdbc.queryForObject("select tenant_id, restaurant_id from menu_categories where id = ?",
            (rs, n) -> new Object[] {rs.getObject(1), rs.getObject(2)}, id(first));
        assertThat(row).containsExactly(tenantA, restaurantA);
    }

    @Test
    void createAppendsAfterTheHighestOrderEvenWithGaps() throws Exception {
        insertCategory(tenantA, restaurantA, "Old", 7);
        assertThat(json(createCategory(Persona.OWNER_A, restaurantA, body("name", "New"))).get("displayOrder").asInt())
            .isEqualTo(8);
    }

    @Test
    void duplicateNamesAreAllowedBecauseTheSchemaHasNoUniqueConstraint() throws Exception {
        category(restaurantA, "Burgers");
        createCategory(Persona.OWNER_A, restaurantA, body("name", "Burgers")).andExpect(status().isCreated());
        assertThat(names(categories(restaurantA))).containsExactly("Burgers", "Burgers");
    }

    @Test
    void invalidCreateBodiesAre400() throws Exception {
        for (Object name : new Object[] {"", "   ", "x".repeat(101)}) {
            createCategory(Persona.OWNER_A, restaurantA, body("name", name))
                .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.name").exists());
        }
        createCategory(Persona.OWNER_A, restaurantA, body("name", "x".repeat(100))).andExpect(status().isCreated());
        createCategory(Persona.OWNER_A, restaurantA, body()).andExpect(problem(400, VALIDATION_FAILED));
        createCategory(Persona.OWNER_A, restaurantA, body("name", "Drinks", "colour", "red"))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.colour").value("is not a known field"));
        createCategory(Persona.OWNER_A, restaurantA, body("name", "Drinks", "displayOrder", 1))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.displayOrder").exists());
        createCategory(Persona.OWNER_A, restaurantA, body("name", "Drinks", "isActive", "maybe"))
            .andExpect(problem(400, VALIDATION_FAILED));
        assertThat(count("select count(*) from menu_categories where name = 'Drinks'")).isZero();
    }

    @Test
    void restaurantOrTenantInTheBodyIsRejectedAsUnknown_BR001() throws Exception {
        createCategory(Persona.OWNER_A, restaurantA, body("name", "Drinks", "restaurantId", restaurantA2))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.restaurantId").exists());
        createCategory(Persona.OWNER_A, restaurantA, body("name", "Drinks", "tenantId", tenantB))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.tenantId").exists());
        UUID burgers = category(restaurantA, "Burgers");
        updateCategory(Persona.OWNER_A, burgers, body("restaurantId", restaurantA2))
            .andExpect(problem(400, VALIDATION_FAILED));
        assertThat(count("select count(*) from menu_categories where restaurant_id <> ?", restaurantA)).isZero();
    }

    @Test
    void renameActivateAndDeactivate_FR021() throws Exception {
        UUID burgers = category(restaurantA, "Burgers");

        JsonNode renamed = json(updateCategory(Persona.MANAGER_A1, burgers, body("name", " Smash Burgers "))
            .andExpect(status().isOk()));
        assertThat(renamed.get("name").asString()).isEqualTo("Smash Burgers");
        assertThat(renamed.get("isActive").asBoolean()).isTrue();

        JsonNode inactive = json(updateCategory(Persona.OWNER_A, burgers, body("isActive", false)));
        assertThat(inactive.get("isActive").asBoolean()).isFalse();
        assertThat(inactive.get("name").asString()).isEqualTo("Smash Burgers");
        assertThat(inactive.get("displayOrder").asInt()).isEqualTo(1);

        assertThat(json(updateCategory(Persona.OWNER_A, burgers, body("isActive", true))).get("isActive").asBoolean())
            .isTrue();
        // Nothing is deleted, and inactive categories are still listed (ADR-12).
        updateCategory(Persona.OWNER_A, burgers, body("isActive", false));
        assertThat(categories(restaurantA).get(0).get("isActive").asBoolean()).isFalse();
    }

    @Test
    void noOpAndSameNameChangeNothing() throws Exception {
        UUID burgers = category(restaurantA, "Burgers");
        Object before = jdbc.queryForObject("select updated_at from menu_categories where id = ?", Object.class, burgers);

        updateCategory(Persona.OWNER_A, burgers, body()).andExpect(status().isOk());
        updateCategory(Persona.OWNER_A, burgers, body("name", "Burgers", "isActive", true))
            .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Burgers"));

        assertThat(jdbc.queryForObject("select updated_at from menu_categories where id = ?", Object.class, burgers))
            .isEqualTo(before);
        assertThat(menuAuditCount()).isZero();
    }

    @Test
    void explicitNullAndInvalidPatchValuesAre400() throws Exception {
        UUID burgers = category(restaurantA, "Burgers");
        updateCategory(Persona.OWNER_A, burgers, body("name", null))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.name").exists());
        updateCategory(Persona.OWNER_A, burgers, body("isActive", null))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.isActive").exists());
        updateCategory(Persona.OWNER_A, burgers, body("name", "  ")).andExpect(problem(400, VALIDATION_FAILED));
        updateCategory(Persona.OWNER_A, burgers, body("name", "x".repeat(101))).andExpect(problem(400, VALIDATION_FAILED));
        updateCategory(Persona.OWNER_A, burgers, body("displayOrder", 5)).andExpect(problem(400, VALIDATION_FAILED));
        assertThat(names(categories(restaurantA))).containsExactly("Burgers");
    }

    @Test
    void categoryOfAnotherRestaurantOrTenantInThePathIs404() throws Exception {
        UUID pizzas = category(restaurantA2, "Pizzas");
        UUID otherTenants = insertCategory(tenantB, restaurantB, "Rice", 1);

        updateCategory(Persona.OWNER_A, pizzas, body("name", "x")).andExpect(problem(404, MENU_CATEGORY_NOT_FOUND));
        updateCategory(Persona.OWNER_A, otherTenants, body("name", "x")).andExpect(problem(404, MENU_CATEGORY_NOT_FOUND));
        updateCategory(Persona.OWNER_A, UUID.randomUUID(), body("name", "x"))
            .andExpect(problem(404, MENU_CATEGORY_NOT_FOUND));
        performJson(Persona.OWNER_A, patch(CATEGORY, tenantA, restaurantA, "nope"), body("name", "x"))
            .andExpect(problem(404, MENU_CATEGORY_NOT_FOUND));
        assertThat(count("select count(*) from menu_categories where name = 'x'")).isZero();
    }

    @Test
    void listIsOrderedByDisplayOrderThenNameThenIdAndIncludesInactive() throws Exception {
        insertCategory(tenantA, restaurantA, "Drinks", 2);
        insertCategory(tenantA, restaurantA, "burgers", 2);
        insertCategory(tenantA, restaurantA, "Sides", 1);
        UUID inactive = insertCategory(tenantA, restaurantA, "Desserts", 3);
        jdbc.update("update menu_categories set is_active = false where id = ?", inactive);
        insertCategory(tenantA, restaurantA2, "Pizzas", 0);
        insertCategory(tenantB, restaurantB, "Rice", 0);

        assertThat(names(categories(restaurantA))).containsExactly("Sides", "burgers", "Drinks", "Desserts");
    }

    // ----------------------------------------------------------------- reorder

    @Test
    void reorderSetsOrdersOneToN_FR021() throws Exception {
        UUID burgers = category(restaurantA, "Burgers");
        UUID drinks = category(restaurantA, "Drinks");
        UUID sides = category(restaurantA, "Sides");
        updateCategory(Persona.OWNER_A, drinks, body("isActive", false));

        JsonNode list = json(reorder(Persona.MANAGER_A1, restaurantA, List.of(sides, drinks, burgers))
            .andExpect(status().isOk()));

        assertThat(names(list)).containsExactly("Sides", "Drinks", "Burgers");
        assertThat(list.values().stream().map(c -> c.get("displayOrder").asInt()).toList()).containsExactly(1, 2, 3);
        assertThat(names(categories(restaurantA))).containsExactly("Sides", "Drinks", "Burgers");
    }

    @Test
    void reorderWithAnyListOtherThanExactlyTheCategoriesIs422() throws Exception {
        UUID burgers = category(restaurantA, "Burgers");
        UUID drinks = category(restaurantA, "Drinks");
        UUID pizzas = category(restaurantA2, "Pizzas");
        UUID otherTenants = insertCategory(tenantB, restaurantB, "Rice", 1);

        List<List<UUID>> invalid = List.of(
            List.of(burgers),                          // missing
            List.of(burgers, drinks, UUID.randomUUID()), // extra, unknown
            List.of(burgers, burgers),                 // duplicate (same size)
            List.of(burgers, drinks, drinks),          // duplicate
            List.of(burgers, pizzas),                  // another restaurant's
            List.of(drinks, otherTenants),             // another tenant's
            List.of());
        for (List<UUID> ids : invalid) {
            reorder(Persona.OWNER_A, restaurantA, ids).andExpect(problem(422, INVALID_ORDER));
        }
        assertThat(names(categories(restaurantA))).containsExactly("Burgers", "Drinks");
        assertThat(names(categories(restaurantA2))).containsExactly("Pizzas");
    }

    @Test
    void reorderBodyErrorsAre400AndAnEmptyListIsValidWithoutCategories() throws Exception {
        reorder(Persona.OWNER_A, restaurantA, List.of()).andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
        reorder(Persona.OWNER_A, restaurantA, List.of("not-a-uuid")).andExpect(problem(400, VALIDATION_FAILED));
        List<Object> withNull = new ArrayList<>();
        withNull.add(null);
        reorder(Persona.OWNER_A, restaurantA, withNull).andExpect(problem(400, VALIDATION_FAILED));
        performJson(Persona.OWNER_A, put(CATEGORY_ORDER, tenantA, restaurantA), body())
            .andExpect(problem(400, VALIDATION_FAILED))
            .andExpect(jsonPath("$.errors.orderedIds").exists());
    }
}
