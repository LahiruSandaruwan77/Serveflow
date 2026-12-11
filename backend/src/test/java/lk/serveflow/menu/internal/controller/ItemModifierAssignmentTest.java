package lk.serveflow.menu.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

/**
 * Attaching modifier groups to menu items and reading them back on every item endpoint (FR-078, BR-005,
 * BR-030, decision D2, SRS 5.2, issue #34).
 */
class ItemModifierAssignmentTest extends MenuTestSupport {

    private UUID burgers;
    private UUID smash;
    private UUID size;
    private UUID sauces;
    private UUID extras;

    @BeforeEach
    void seedMenu() throws Exception {
        burgers = category(restaurantA, "Burgers");
        smash = id(item(burgers, "Classic Smash", "1450.00"));
        size = id(group(restaurantA, "Size", 1, 1, List.of(option("Regular", 0), option("Large", 250))));
        sauces = id(group(restaurantA, "Sauces", 0, 2, List.of(option("Chilli", 0))));
        extras = id(group(restaurantA, "Extras", 0, 3, List.of(option("Cheese", 100))));
    }

    private JsonNode getItem(UUID itemId) throws Exception {
        return json(perform(Persona.OWNER_A, get(ITEM, tenantA, restaurantA, itemId)).andExpect(status().isOk()));
    }

    private static List<UUID> groupIds(JsonNode modifierGroups) {
        return modifierGroups.values().stream().map(MenuTestSupport::id).toList();
    }

    private List<UUID> storedGroupIds(UUID itemId) {
        return jdbc.queryForList("select modifier_group_id from item_modifier_groups where menu_item_id = ? "
            + "order by display_order", UUID.class, itemId);
    }

    private JsonNode usedByItems(UUID groupId) throws Exception {
        return json(perform(Persona.OWNER_A, get(GROUP, tenantA, restaurantA, groupId)).andExpect(status().isOk()))
            .get("usedByItems");
    }

    @Test
    void attachInOrderAndReadItBackOnEveryItemEndpoint_FR078_D2() throws Exception {
        JsonNode response = json(assignGroups(Persona.MANAGER_A1, smash, List.of(sauces, size, extras))
            .andExpect(status().isOk()));

        assertThat(groupIds(response)).containsExactly(sauces, size, extras);
        assertThat(names(response)).containsExactly("Sauces", "Size", "Extras");
        assertThat(response.get(0).propertyNames()).containsExactlyInAnyOrder("id", "name", "isActive");
        assertThat(response.get(0).get("isActive").asBoolean()).isTrue();
        assertThat(jdbc.queryForList("select display_order from item_modifier_groups where menu_item_id = ? "
            + "order by display_order", Integer.class, smash)).containsExactly(1, 2, 3);
        assertThat(jdbc.queryForList("select distinct tenant_id from item_modifier_groups", UUID.class))
            .containsExactly(tenantA);
        assertThat(jdbc.queryForList("select distinct restaurant_id from item_modifier_groups", UUID.class))
            .containsExactly(restaurantA);

        // GET item, the paged list, and the item PATCH response all carry the same list.
        assertThat(getItem(smash).get("modifierGroups")).isEqualTo(response);
        JsonNode page = json(perform(Persona.OWNER_A, get(ITEMS, tenantA, restaurantA)).andExpect(status().isOk()));
        assertThat(page.get("items").get(0).get("modifierGroups")).isEqualTo(response);
        JsonNode patched = json(updateItem(Persona.OWNER_A, smash, body("name", "Smash")).andExpect(status().isOk()));
        assertThat(patched.get("modifierGroups")).isEqualTo(response);
        // A new item starts without groups.
        JsonNode created = item(burgers, "Fries", "450.00");
        assertThat(created.get("modifierGroups").isEmpty()).isTrue();
        assertThat(getItem(id(created)).get("modifierGroups").isEmpty()).isTrue();
        assertThat(menuAuditCount()).isZero();
    }

    @Test
    void replaceWithAnotherOrderAndEmptyListDetachesAll() throws Exception {
        assignGroups(Persona.OWNER_A, smash, List.of(size, sauces)).andExpect(status().isOk());

        JsonNode replaced = json(assignGroups(Persona.OWNER_A, smash, List.of(extras, size)).andExpect(status().isOk()));
        assertThat(groupIds(replaced)).containsExactly(extras, size);
        assertThat(storedGroupIds(smash)).containsExactly(extras, size);
        assertThat(groupIds(getItem(smash).get("modifierGroups"))).containsExactly(extras, size);

        JsonNode none = json(assignGroups(Persona.OWNER_A, smash, List.of()).andExpect(status().isOk()));
        assertThat(none.isEmpty()).isTrue();
        assertThat(storedGroupIds(smash)).isEmpty();
        assertThat(getItem(smash).get("modifierGroups").isEmpty()).isTrue();
        // Detaching never touches the groups or their options (ADR-12, BR-030).
        assertThat(count("select count(*) from modifier_groups")).isEqualTo(3);
        assertThat(count("select count(*) from modifier_options")).isEqualTo(4);
    }

    @Test
    void anIdenticalPutIsIdempotentAndKeepsTheRows() throws Exception {
        assignGroups(Persona.OWNER_A, smash, List.of(size, sauces)).andExpect(status().isOk());
        List<UUID> rows = jdbc.queryForList("select id from item_modifier_groups order by display_order", UUID.class);

        JsonNode again = json(assignGroups(Persona.OWNER_A, smash, List.of(size, sauces)).andExpect(status().isOk()));

        assertThat(groupIds(again)).containsExactly(size, sauces);
        assertThat(jdbc.queryForList("select id from item_modifier_groups order by display_order", UUID.class))
            .isEqualTo(rows);
        // The same groups in another order is a change.
        assignGroups(Persona.OWNER_A, smash, List.of(sauces, size)).andExpect(status().isOk());
        assertThat(storedGroupIds(smash)).containsExactly(sauces, size);
    }

    @Test
    void assigningDoesNotTouchTheItemsUpdatedAt() throws Exception {
        jdbc.update("update menu_items set updated_at = '2020-01-01T00:00:00Z' where id = ?", smash);
        Timestamp before = jdbc.queryForObject("select updated_at from menu_items where id = ?", Timestamp.class, smash);

        assignGroups(Persona.OWNER_A, smash, List.of(size)).andExpect(status().isOk());
        assignGroups(Persona.OWNER_A, smash, List.of()).andExpect(status().isOk());

        assertThat(jdbc.queryForObject("select updated_at from menu_items where id = ?", Timestamp.class, smash))
            .isEqualTo(before);
    }

    @Test
    void theSameGroupTwiceIs400() throws Exception {
        assignGroups(Persona.OWNER_A, smash, List.of(size, sauces, size))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.groupIds").exists());
        assertThat(storedGroupIds(smash)).isEmpty();
    }

    @Test
    void malformedBodiesAre400() throws Exception {
        List<Object> withNull = new ArrayList<>(List.of(size));
        withNull.add(null);
        assignGroups(Persona.OWNER_A, smash, withNull).andExpect(problem(400, VALIDATION_FAILED));
        assignGroups(Persona.OWNER_A, smash, List.of("not-a-uuid")).andExpect(problem(400, VALIDATION_FAILED));
        perform(Persona.OWNER_A, put(ITEM_GROUPS, tenantA, restaurantA, smash)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.groupIds").exists());
        perform(Persona.OWNER_A, json(put(ITEM_GROUPS, tenantA, restaurantA, smash),
                body("groupIds", List.of(size), "restaurantId", restaurantA)))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.restaurantId").exists());

        List<UUID> fiftyOne = new ArrayList<>();
        for (int i = 0; i < 51; i++) {
            fiftyOne.add(UUID.randomUUID());
        }
        assignGroups(Persona.OWNER_A, smash, fiftyOne)
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.groupIds").exists());
        assertThat(storedGroupIds(smash)).isEmpty();
    }

    @Test
    void fiftyGroupsFit() throws Exception {
        List<UUID> fifty = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            fifty.add(insertGroup(tenantA, restaurantA, "Group " + i, 0, 1));
        }
        assertThat(json(assignGroups(Persona.OWNER_A, smash, fifty).andExpect(status().isOk())).size()).isEqualTo(50);
        assertThat(storedGroupIds(smash)).containsExactlyElementsOf(fifty);
    }

    @Test
    void aGroupOfAnotherRestaurantOrTenantIs422NeverA500_BR005() throws Exception {
        UUID otherRestaurants = insertGroup(tenantA, restaurantA2, "Crust", 0, 1);
        UUID otherTenants = insertGroup(tenantB, restaurantB, "Spice", 0, 1);
        assignGroups(Persona.OWNER_A, smash, List.of(size)).andExpect(status().isOk());

        for (UUID groupId : List.of(otherRestaurants, otherTenants, UUID.randomUUID())) {
            assignGroups(Persona.OWNER_A, smash, List.of(sauces, groupId))
                .andExpect(problem(422, MODIFIER_GROUP_NOT_FOUND));
        }
        // Nothing changed.
        assertThat(storedGroupIds(smash)).containsExactly(size);
    }

    @Test
    void anItemOfAnotherRestaurantOrTenantInThePathIs404() throws Exception {
        UUID pizzas = insertCategory(tenantA, restaurantA2, "Pizzas", 1);
        UUID margherita = insertItem(tenantA, restaurantA2, pizzas, "Margherita", "2100.00", 1);
        UUID rice = insertCategory(tenantB, restaurantB, "Rice", 1);
        UUID kottu = insertItem(tenantB, restaurantB, rice, "Kottu", "900.00", 1);

        for (UUID itemId : List.of(margherita, kottu, UUID.randomUUID())) {
            assignGroups(Persona.OWNER_A, itemId, List.of()).andExpect(problem(404, ITEM_NOT_FOUND));
        }
        perform(Persona.OWNER_A, json(put(ITEM_GROUPS, tenantA, restaurantA, "not-a-uuid"), body("groupIds", List.of())))
            .andExpect(problem(404, ITEM_NOT_FOUND));
        assertThat(count("select count(*) from item_modifier_groups")).isZero();
    }

    @Test
    void anInactiveGroupCanBeAttachedAndIsShownInactive() throws Exception {
        updateGroup(Persona.OWNER_A, extras, body("isActive", false)).andExpect(status().isOk());

        JsonNode response = json(assignGroups(Persona.OWNER_A, smash, List.of(size, extras)).andExpect(status().isOk()));

        assertThat(response.get(1).get("id").asString()).isEqualTo(extras.toString());
        assertThat(response.get(1).get("isActive").asBoolean()).isFalse();
        assertThat(getItem(smash).get("modifierGroups").get(1).get("isActive").asBoolean()).isFalse();
        // Deactivating an attached group shows up too; it stays attached.
        updateGroup(Persona.OWNER_A, size, body("isActive", false, "name", "Sizes")).andExpect(status().isOk());
        JsonNode first = getItem(smash).get("modifierGroups").get(0);
        assertThat(first.get("name").asString()).isEqualTo("Sizes");
        assertThat(first.get("isActive").asBoolean()).isFalse();
    }

    @Test
    void usedByItemsListsActiveAndInactiveItemsByName() throws Exception {
        UUID bacon = id(item(burgers, "bacon Smash", "1950.00"));
        UUID avocado = id(item(burgers, "Avocado", "1650.00"));
        updateItem(Persona.OWNER_A, avocado, body("isActive", false)).andExpect(status().isOk());
        for (UUID itemId : List.of(smash, bacon, avocado)) {
            assignGroups(Persona.OWNER_A, itemId, List.of(size)).andExpect(status().isOk());
        }
        assignGroups(Persona.OWNER_A, bacon, List.of(sauces, size)).andExpect(status().isOk());

        JsonNode used = usedByItems(size);
        assertThat(names(used)).containsExactly("Avocado", "bacon Smash", "Classic Smash");
        assertThat(used.get(0).propertyNames()).containsExactlyInAnyOrder("id", "name");
        assertThat(used.get(0).get("id").asString()).isEqualTo(avocado.toString());
        assertThat(names(usedByItems(sauces))).containsExactly("bacon Smash");
        assertThat(usedByItems(extras).isEmpty()).isTrue();

        assignGroups(Persona.OWNER_A, bacon, List.of(sauces)).andExpect(status().isOk());
        assertThat(names(usedByItems(size))).containsExactly("Avocado", "Classic Smash");
        assignGroups(Persona.OWNER_A, smash, List.of()).andExpect(status().isOk());
        assertThat(names(usedByItems(size))).containsExactly("Avocado");
    }

    @Test
    void itemsKeepTheirOwnGroupsAndOrder() throws Exception {
        UUID fries = id(item(burgers, "Fries", "450.00"));
        assignGroups(Persona.OWNER_A, smash, List.of(size, sauces)).andExpect(status().isOk());
        assignGroups(Persona.OWNER_A, fries, List.of(sauces, extras, size)).andExpect(status().isOk());

        assignGroups(Persona.OWNER_A, fries, List.of(extras)).andExpect(status().isOk());

        assertThat(storedGroupIds(smash)).containsExactly(size, sauces);
        JsonNode page = json(perform(Persona.OWNER_A, get(ITEMS, tenantA, restaurantA).param("sort", "name"))
            .andExpect(status().isOk()));
        assertThat(names(page.get("items"))).containsExactly("Classic Smash", "Fries");
        assertThat(groupIds(page.get("items").get(0).get("modifierGroups"))).containsExactly(size, sauces);
        assertThat(groupIds(page.get("items").get(1).get("modifierGroups"))).containsExactly(extras);
    }

    @Test
    void anOptionPriceChangeDoesNotTouchTheAssignment_BR009() throws Exception {
        assignGroups(Persona.OWNER_A, smash, List.of(size)).andExpect(status().isOk());
        UUID large = jdbc.queryForObject("select id from modifier_options where name = 'Large'", UUID.class);
        updateOption(Persona.OWNER_A, size, large, body("additionalPrice", new BigDecimal("300.00")))
            .andExpect(status().isOk());
        assertThat(storedGroupIds(smash)).containsExactly(size);
    }
}
