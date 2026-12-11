package lk.serveflow.menu.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import lk.serveflow.shared.testsupport.StatementCounter;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

/**
 * Modifier groups and options: create, read, edit, reorder and the "enough active options" rule (FR-076,
 * FR-077, BR-005, BR-009, ADR-06, ADR-12, FR-068, NFR-011, SRS 5.2, issue #34).
 */
class ModifierGroupControllerTest extends MenuTestSupport {

    private static List<Map<String, Object>> sizes() {
        return List.of(option("Regular", 0), option("Large", new BigDecimal("250.00")));
    }

    private Map<String, Object> groupRow(UUID groupId) {
        return jdbc.queryForMap("select * from modifier_groups where id = ?", groupId);
    }

    private Map<String, Object> optionRow(UUID optionId) {
        return jdbc.queryForMap("select * from modifier_options where id = ?", optionId);
    }

    private JsonNode getGroup(UUID groupId) throws Exception {
        return json(perform(Persona.OWNER_A, get(GROUP, tenantA, restaurantA, groupId)).andExpect(status().isOk()));
    }

    private Timestamp groupUpdatedAt(UUID groupId) {
        return jdbc.queryForObject("select updated_at from modifier_groups where id = ?", Timestamp.class, groupId);
    }

    // ----------------------------------------------------------------- create

    @Test
    void createWithOptionsInOrderWithDefaults_FR076_FR077() throws Exception {
        JsonNode group = json(createGroup(Persona.MANAGER_A1, restaurantA, groupBody("  Size ", 1, 1, List.of(
                body("name", " Regular "), option("Large", new BigDecimal("250.00")),
                body("name", "Huge", "additionalPrice", 400, "isActive", false))))
            .andExpect(status().isCreated()));

        assertThat(group.propertyNames()).containsExactlyInAnyOrder("id", "name", "minSelections", "maxSelections",
            "isActive", "options");
        assertThat(group.get("name").asString()).isEqualTo("Size");
        assertThat(group.get("minSelections").asInt()).isEqualTo(1);
        assertThat(group.get("maxSelections").asInt()).isEqualTo(1);
        assertThat(group.get("isActive").asBoolean()).isTrue();
        JsonNode options = group.get("options");
        assertThat(names(options)).containsExactly("Regular", "Large", "Huge");
        assertThat(options.get(0).propertyNames()).containsExactlyInAnyOrder("id", "name", "additionalPrice",
            "displayOrder", "isActive");
        assertThat(options.values().stream().map(o -> o.get("displayOrder").asInt()).toList()).containsExactly(1, 2, 3);
        assertThat(options.get(0).get("additionalPrice").decimalValue()).isEqualByComparingTo("0");
        assertThat(options.get(0).get("isActive").asBoolean()).isTrue();
        assertThat(options.get(2).get("isActive").asBoolean()).isFalse();

        Map<String, Object> row = groupRow(id(group));
        assertThat(row.get("tenant_id")).isEqualTo(tenantA);
        assertThat(row.get("restaurant_id")).isEqualTo(restaurantA);
        assertThat(optionRow(id(options.get(1))).get("additional_price")).isEqualTo(new BigDecimal("250.00"));
        assertThat(optionRow(id(options.get(1))).get("tenant_id")).isEqualTo(tenantA);
        assertThat(optionRow(id(options.get(1))).get("modifier_group_id")).isEqualTo(id(group));
        assertThat(menuAuditCount()).isZero();
    }

    @Test
    void pricesAreReturnedWithExactlyTwoDecimals_ADR06() throws Exception {
        String created = createGroup(Persona.OWNER_A, restaurantA, groupBody("Size", 0, 1,
                List.of(option("Regular", 0), option("Large", 250), option("Huge", new BigDecimal("1.5E2")))))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        assertThat(created).contains("\"additionalPrice\":0.00", "\"additionalPrice\":250.00",
            "\"additionalPrice\":150.00");
        UUID groupId = UUID.fromString(JSON.readTree(created).get("id").asString());
        String read = perform(Persona.OWNER_A, get(GROUP, tenantA, restaurantA, groupId))
            .andReturn().getResponse().getContentAsString();
        assertThat(read).contains("\"additionalPrice\":250.00");
    }

    @Test
    void emptyOptionsAreAllowedOnlyWhenMinIsZero() throws Exception {
        JsonNode group = group(restaurantA, "Extras", 0, 3, List.of());
        assertThat(group.get("options").isEmpty()).isTrue();

        createGroup(Persona.OWNER_A, restaurantA, groupBody("Size", 1, 1, List.of()))
            .andExpect(problem(422, GROUP_MIN_EXCEEDS_OPTIONS));
        // Only active options count.
        createGroup(Persona.OWNER_A, restaurantA, groupBody("Size", 1, 1,
                List.of(body("name", "Regular", "isActive", false))))
            .andExpect(problem(422, GROUP_MIN_EXCEEDS_OPTIONS));
        createGroup(Persona.OWNER_A, restaurantA, groupBody("Sauces", 2, 3, List.of(option("Chilli", 0))))
            .andExpect(problem(422, GROUP_MIN_EXCEEDS_OPTIONS));
        assertThat(count("select count(*) from modifier_groups")).isEqualTo(1);
        assertThat(count("select count(*) from modifier_options")).isZero();

        // A group created inactive follows the same rule.
        createGroup(Persona.OWNER_A, restaurantA, with(groupBody("Size", 1, 1, List.of()), "isActive", false))
            .andExpect(problem(422, GROUP_MIN_EXCEEDS_OPTIONS));
        JsonNode inactive = json(createGroup(Persona.OWNER_A, restaurantA,
                with(groupBody("Size", 1, 1, sizes()), "isActive", false))
            .andExpect(status().isCreated()));
        assertThat(inactive.get("isActive").asBoolean()).isFalse();
    }

    private static Map<String, Object> with(Map<String, Object> body, String key, Object value) {
        body.put(key, value);
        return body;
    }

    @Test
    void invalidSelectionsAre400_FR076() throws Exception {
        createGroup(Persona.OWNER_A, restaurantA, groupBody("Size", 2, 1, sizes()))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.maxSelections").exists());
        createGroup(Persona.OWNER_A, restaurantA, groupBody("Size", 0, 0, sizes()))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.maxSelections").exists());
        createGroup(Persona.OWNER_A, restaurantA, groupBody("Size", -1, 1, sizes()))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.minSelections").exists());
        createGroup(Persona.OWNER_A, restaurantA, with(groupBody("Size", 0, 1, sizes()), "minSelections", null))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.minSelections").exists());
        createGroup(Persona.OWNER_A, restaurantA, body("name", "Size", "minSelections", 0, "options", sizes()))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.maxSelections").exists());
        createGroup(Persona.OWNER_A, restaurantA, with(groupBody("Size", 0, 1, sizes()), "maxSelections", "one"))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.maxSelections").exists());
        createGroup(Persona.OWNER_A, restaurantA, body("name", "Size", "minSelections", 0, "maxSelections", 1))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.options").exists());
        // A min above max is 400 even when the group also has too few options: 400 comes first.
        createGroup(Persona.OWNER_A, restaurantA, groupBody("Size", 3, 2, List.of()))
            .andExpect(problem(400, VALIDATION_FAILED));
        assertThat(count("select count(*) from modifier_groups")).isZero();
    }

    @Test
    void invalidNamesNullsAndUnknownFieldsAre400() throws Exception {
        createGroup(Persona.OWNER_A, restaurantA, groupBody("   ", 0, 1, sizes()))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.name").exists());
        createGroup(Persona.OWNER_A, restaurantA, groupBody("x".repeat(101), 0, 1, sizes()))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.name").exists());
        createGroup(Persona.OWNER_A, restaurantA, groupBody(null, 0, 1, sizes()))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.name").exists());
        createGroup(Persona.OWNER_A, restaurantA, groupBody("Size", 0, 1, List.of(option(" ", 0))))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors['options[0].name']").exists());
        createGroup(Persona.OWNER_A, restaurantA, groupBody("Size", 0, 1,
                List.of(option("Regular", 0), option("y".repeat(101), 0))))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors['options[1].name']").exists());
        List<Object> withNull = new ArrayList<>();
        withNull.add(null);
        createGroup(Persona.OWNER_A, restaurantA, groupBody("Size", 0, 1, withNull))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors['options[0]']").exists());
        createGroup(Persona.OWNER_A, restaurantA, with(groupBody("Size", 0, 1, sizes()), "restaurantId", restaurantA2))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.restaurantId").exists());
        createGroup(Persona.OWNER_A, restaurantA, groupBody("Size", 0, 1,
                List.of(body("name", "Regular", "groupId", UUID.randomUUID()))))
            .andExpect(problem(400, VALIDATION_FAILED));
        assertThat(count("select count(*) from modifier_groups")).isZero();

        // The maximum lengths fit, after trimming.
        JsonNode longest = group(restaurantA, " " + "x".repeat(100) + " ", 0, 1, List.of(option("y".repeat(100), 0)));
        assertThat(longest.get("name").asString()).hasSize(100);
    }

    @Test
    void namesNeedNotBeUnique_noConstraintInTheSchema() throws Exception {
        group(restaurantA, "Size", 0, 1, List.of(option("Regular", 0), option("Regular", 0)));
        group(restaurantA, "Size", 0, 1, List.of());
        assertThat(count("select count(*) from modifier_groups where name = 'Size'")).isEqualTo(2);
    }

    // ------------------------------------------------------------------- read

    @Test
    void listIsSortedByNameIgnoringCaseWithOptionsInOrder_D2() throws Exception {
        UUID sauces = id(group(restaurantA, "sauces", 0, 2, List.of(option("Chilli", 0))));
        UUID size = id(group(restaurantA, "Size", 1, 1, sizes()));
        UUID extras = id(group(restaurantA, "Extras", 0, 3, List.of()));
        updateGroup(Persona.OWNER_A, extras, body("isActive", false)).andExpect(status().isOk());
        jdbc.update("update modifier_options set display_order = 5 where name = 'Regular'");
        // Another restaurant's and another tenant's groups are never listed.
        insertGroup(tenantA, restaurantA2, "A2 group", 0, 1);
        insertGroup(tenantB, restaurantB, "B group", 0, 1);

        JsonNode list = json(perform(Persona.OWNER_A, get(GROUPS, tenantA, restaurantA)).andExpect(status().isOk()));

        assertThat(names(list)).containsExactly("Extras", "sauces", "Size");
        assertThat(list.values().stream().map(MenuTestSupport::id).toList()).containsExactly(extras, sauces, size);
        assertThat(list.get(0).get("isActive").asBoolean()).isFalse();
        assertThat(list.get(0).has("usedByItems")).isFalse();
        assertThat(names(list.get(2).get("options"))).containsExactly("Large", "Regular");
        assertThat(list.get(0).get("options").isEmpty()).isTrue();
    }

    @Test
    void getHasOptionsAndUsedByItems() throws Exception {
        JsonNode created = group(restaurantA, "Size", 1, 1, sizes());

        JsonNode read = getGroup(id(created));

        assertThat(read.propertyNames()).containsExactlyInAnyOrder("id", "name", "minSelections", "maxSelections",
            "isActive", "options", "usedByItems");
        assertThat(read.get("options")).isEqualTo(created.get("options"));
        assertThat(read.get("usedByItems").isEmpty()).isTrue();
    }

    @Test
    void groupOfAnotherRestaurantOrTenantInThePathIs404_FR007_BR005() throws Exception {
        UUID otherRestaurants = insertGroup(tenantA, restaurantA2, "Crust", 0, 1);
        UUID otherTenants = insertGroup(tenantB, restaurantB, "Spice", 0, 1);
        for (UUID groupId : List.of(otherRestaurants, otherTenants, UUID.randomUUID())) {
            perform(Persona.OWNER_A, get(GROUP, tenantA, restaurantA, groupId)).andExpect(problem(404, GROUP_NOT_FOUND));
            updateGroup(Persona.OWNER_A, groupId, body("name", "X")).andExpect(problem(404, GROUP_NOT_FOUND));
            addOption(Persona.OWNER_A, groupId, option("X", 0)).andExpect(problem(404, GROUP_NOT_FOUND));
            reorderOptions(Persona.OWNER_A, groupId, List.of()).andExpect(problem(404, GROUP_NOT_FOUND));
        }
        perform(Persona.OWNER_A, get(GROUP, tenantA, restaurantA, "not-a-uuid")).andExpect(problem(404, GROUP_NOT_FOUND));
        assertThat(count("select count(*) from modifier_options")).isZero();
        assertThat(count("select count(*) from modifier_groups where name = 'X'")).isZero();
    }

    // ------------------------------------------------------------------- edit

    @Test
    void patchEachField_FR076() throws Exception {
        UUID groupId = id(group(restaurantA, "Size", 0, 1, sizes()));

        JsonNode renamed = json(updateGroup(Persona.MANAGER_A1, groupId, body("name", "  Sizes ")).andExpect(status().isOk()));
        assertThat(renamed.get("name").asString()).isEqualTo("Sizes");
        assertThat(names(renamed.get("options"))).containsExactly("Regular", "Large");
        JsonNode raised = json(updateGroup(Persona.OWNER_A, groupId, body("maxSelections", 2)).andExpect(status().isOk()));
        assertThat(raised.get("maxSelections").asInt()).isEqualTo(2);
        JsonNode required = json(updateGroup(Persona.OWNER_A, groupId, body("minSelections", 2)).andExpect(status().isOk()));
        assertThat(required.get("minSelections").asInt()).isEqualTo(2);
        JsonNode both = json(updateGroup(Persona.OWNER_A, groupId, body("minSelections", 0, "maxSelections", 5))
            .andExpect(status().isOk()));
        assertThat(both.get("minSelections").asInt()).isZero();
        assertThat(both.get("maxSelections").asInt()).isEqualTo(5);

        Map<String, Object> row = groupRow(groupId);
        assertThat(row.get("name")).isEqualTo("Sizes");
        assertThat(row.get("min_selections")).isEqualTo(0);
        assertThat(row.get("max_selections")).isEqualTo(5);
        assertThat(menuAuditCount()).isZero();
    }

    @Test
    void patchChecksTheResultingPairOfSelections() throws Exception {
        UUID groupId = id(group(restaurantA, "Size", 1, 2, sizes()));

        updateGroup(Persona.OWNER_A, groupId, body("minSelections", 3))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.maxSelections").exists());
        updateGroup(Persona.OWNER_A, groupId, body("maxSelections", 0))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.maxSelections").exists());
        updateGroup(Persona.OWNER_A, groupId, body("minSelections", -1))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.minSelections").exists());
        updateGroup(Persona.OWNER_A, groupId, body("minSelections", 2, "maxSelections", 1))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.maxSelections").exists());
        // Lowering max below the current min is the same mistake.
        updateGroup(Persona.OWNER_A, groupId, body("minSelections", 2)).andExpect(status().isOk());
        updateGroup(Persona.OWNER_A, groupId, body("maxSelections", 1))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.maxSelections").exists());
        assertThat(groupRow(groupId).get("max_selections")).isEqualTo(2);
    }

    @Test
    void explicitNullAndUnknownFieldsInPatchAre400() throws Exception {
        UUID groupId = id(group(restaurantA, "Size", 1, 1, sizes()));
        for (String field : List.of("name", "minSelections", "maxSelections", "isActive")) {
            updateGroup(Persona.OWNER_A, groupId, body(field, null))
                .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors." + field).exists());
        }
        updateGroup(Persona.OWNER_A, groupId, body("name", " ")).andExpect(problem(400, VALIDATION_FAILED));
        updateGroup(Persona.OWNER_A, groupId, body("name", "x".repeat(101))).andExpect(problem(400, VALIDATION_FAILED));
        updateGroup(Persona.OWNER_A, groupId, body("restaurantId", restaurantA2))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.restaurantId").exists());
        updateGroup(Persona.OWNER_A, groupId, body("options", List.of()))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.options").exists());
        assertThat(groupRow(groupId).get("name")).isEqualTo("Size");
    }

    @Test
    void raisingMinAboveTheActiveOptionsIs422_lowerIsFine() throws Exception {
        JsonNode group = group(restaurantA, "Sauces", 0, 3, List.of(option("Chilli", 0), option("Garlic", 0),
            body("name", "Mint", "isActive", false)));
        UUID groupId = id(group);

        updateGroup(Persona.OWNER_A, groupId, body("minSelections", 3)).andExpect(problem(422, GROUP_MIN_EXCEEDS_OPTIONS));
        assertThat(groupRow(groupId).get("min_selections")).isEqualTo(0);
        updateGroup(Persona.OWNER_A, groupId, body("minSelections", 2)).andExpect(status().isOk());
        updateGroup(Persona.OWNER_A, groupId, body("minSelections", 1)).andExpect(status().isOk());
        assertThat(groupRow(groupId).get("min_selections")).isEqualTo(1);
    }

    @Test
    void deactivateAndReactivateAGroup_ADR12() throws Exception {
        UUID groupId = id(group(restaurantA, "Size", 1, 1, List.of(option("Regular", 0))));

        JsonNode inactive = json(updateGroup(Persona.OWNER_A, groupId, body("isActive", false)).andExpect(status().isOk()));
        assertThat(inactive.get("isActive").asBoolean()).isFalse();
        assertThat(getGroup(groupId).get("options").size()).isEqualTo(1);
        JsonNode active = json(updateGroup(Persona.OWNER_A, groupId, body("isActive", true)).andExpect(status().isOk()));
        assertThat(active.get("isActive").asBoolean()).isTrue();
        assertThat(count("select count(*) from modifier_groups")).isEqualTo(1);
    }

    @Test
    void aPatchThatChangesNothingWritesNothing() throws Exception {
        UUID groupId = id(group(restaurantA, "Size", 1, 1, sizes()));
        jdbc.update("update modifier_groups set updated_at = '2020-01-01T00:00:00Z' where id = ?", groupId);
        Timestamp before = groupUpdatedAt(groupId);

        updateGroup(Persona.OWNER_A, groupId, body("name", "Size", "minSelections", 1, "maxSelections", 1,
            "isActive", true)).andExpect(status().isOk());
        updateGroup(Persona.OWNER_A, groupId, body()).andExpect(status().isOk());

        assertThat(groupUpdatedAt(groupId)).isEqualTo(before);
        updateGroup(Persona.OWNER_A, groupId, body("name", "Sizes")).andExpect(status().isOk());
        assertThat(groupUpdatedAt(groupId)).isAfter(before);
    }

    // ---------------------------------------------------------------- options

    @Test
    void addOptionIsAppendedWithDefaults_FR077() throws Exception {
        UUID groupId = id(group(restaurantA, "Size", 1, 1, sizes()));
        jdbc.update("update modifier_options set display_order = 7 where name = 'Large'");

        String added = addOption(Persona.MANAGER_A1, groupId, body("name", "  Medium "))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        JsonNode option = JSON.readTree(added);
        assertThat(option.propertyNames()).containsExactlyInAnyOrder("id", "name", "additionalPrice", "displayOrder",
            "isActive");
        assertThat(option.get("name").asString()).isEqualTo("Medium");
        assertThat(option.get("displayOrder").asInt()).isEqualTo(8);
        assertThat(option.get("isActive").asBoolean()).isTrue();
        assertThat(added).contains("\"additionalPrice\":0.00");

        JsonNode inactive = json(addOption(Persona.OWNER_A, groupId,
                body("name", "Jumbo", "additionalPrice", new BigDecimal("399.5"), "isActive", false))
            .andExpect(status().isCreated()));
        assertThat(inactive.get("displayOrder").asInt()).isEqualTo(9);
        assertThat(inactive.get("isActive").asBoolean()).isFalse();
        assertThat(optionRow(id(inactive)).get("modifier_group_id")).isEqualTo(groupId);
        assertThat(names(getGroup(groupId).get("options"))).containsExactly("Regular", "Large", "Medium", "Jumbo");

        // The first option of an empty group gets order 1.
        UUID empty = id(group(restaurantA, "Extras", 0, 2, List.of()));
        assertThat(json(addOption(Persona.OWNER_A, empty, option("Cheese", 100)).andExpect(status().isCreated()))
            .get("displayOrder").asInt()).isEqualTo(1);
        assertThat(menuAuditCount()).isZero();
    }

    @Test
    void invalidOptionBodiesAre400_ADR06() throws Exception {
        UUID groupId = id(group(restaurantA, "Size", 0, 1, List.of()));
        for (Object price : new Object[] {new BigDecimal("1.999"), -1, new BigDecimal("-0.01"), "abc",
                new BigDecimal("12345678901.00"), new BigDecimal("1E-5")}) {
            addOption(Persona.OWNER_A, groupId, option("Large", price))
                .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.additionalPrice").exists());
            createGroup(Persona.OWNER_A, restaurantA, groupBody("Size", 0, 1, List.of(option("Large", price))))
                .andExpect(problem(400, VALIDATION_FAILED))
                .andExpect(jsonPath("$.errors['options[0].additionalPrice']").exists());
        }
        addOption(Persona.OWNER_A, groupId, option(" ", 0)).andExpect(problem(400, VALIDATION_FAILED));
        addOption(Persona.OWNER_A, groupId, option("x".repeat(101), 0)).andExpect(problem(400, VALIDATION_FAILED));
        addOption(Persona.OWNER_A, groupId, body("name", "Large", "displayOrder", 1))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.displayOrder").exists());
        // The largest numeric(12,2) value fits.
        addOption(Persona.OWNER_A, groupId, option("Gold", new BigDecimal("9999999999.99")))
            .andExpect(status().isCreated());
        assertThat(count("select count(*) from modifier_options")).isEqualTo(1);
    }

    @Test
    void patchEachOptionField_FR077() throws Exception {
        JsonNode group = group(restaurantA, "Size", 0, 1, sizes());
        UUID groupId = id(group);
        UUID large = optionIds(group).get(1);

        JsonNode renamed = json(updateOption(Persona.MANAGER_A1, groupId, large, body("name", " Big "))
            .andExpect(status().isOk()));
        assertThat(renamed.get("name").asString()).isEqualTo("Big");
        String priced = updateOption(Persona.OWNER_A, groupId, large, body("additionalPrice", 300))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(priced).contains("\"additionalPrice\":300.00");
        JsonNode inactive = json(updateOption(Persona.OWNER_A, groupId, large, body("isActive", false))
            .andExpect(status().isOk()));
        assertThat(inactive.get("isActive").asBoolean()).isFalse();
        assertThat(inactive.get("displayOrder").asInt()).isEqualTo(2);

        Map<String, Object> row = optionRow(large);
        assertThat(row.get("name")).isEqualTo("Big");
        assertThat(row.get("additional_price")).isEqualTo(new BigDecimal("300.00"));
        assertThat(row.get("is_active")).isEqualTo(false);
        assertThat(row.get("modifier_group_id")).isEqualTo(groupId);
    }

    @Test
    void invalidOptionPatchesAre400() throws Exception {
        JsonNode group = group(restaurantA, "Size", 0, 1, sizes());
        UUID groupId = id(group);
        UUID large = optionIds(group).get(1);
        for (String field : List.of("name", "additionalPrice", "isActive")) {
            updateOption(Persona.OWNER_A, groupId, large, body(field, null))
                .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors." + field).exists());
        }
        for (Object price : new Object[] {new BigDecimal("1.999"), -1, "abc", new BigDecimal("12345678901.00")}) {
            updateOption(Persona.OWNER_A, groupId, large, body("additionalPrice", price))
                .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.additionalPrice").exists());
        }
        // An option can never move to another group: there is no such field.
        UUID other = id(group(restaurantA, "Extras", 0, 1, List.of()));
        updateOption(Persona.OWNER_A, groupId, large, body("groupId", other))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.groupId").exists());
        assertThat(optionRow(large).get("additional_price")).isEqualTo(new BigDecimal("250.00"));
        assertThat(optionRow(large).get("modifier_group_id")).isEqualTo(groupId);
    }

    @Test
    void deactivatingAnOptionTheGroupNeedsIs422_FR077() throws Exception {
        JsonNode group = group(restaurantA, "Size", 1, 1, List.of(option("Regular", 0), option("Large", 250)));
        UUID groupId = id(group);
        UUID regular = optionIds(group).get(0);
        UUID large = optionIds(group).get(1);

        // Enough left: 200.
        updateOption(Persona.OWNER_A, groupId, regular, body("isActive", false)).andExpect(status().isOk());
        // The last active option of a required group: 422, nothing changed (not even the name sent with it).
        updateOption(Persona.OWNER_A, groupId, large, body("isActive", false, "name", "Big"))
            .andExpect(problem(422, GROUP_MIN_EXCEEDS_OPTIONS));
        assertThat(optionRow(large).get("is_active")).isEqualTo(true);
        assertThat(optionRow(large).get("name")).isEqualTo("Large");

        // Also while the group itself is inactive.
        updateGroup(Persona.OWNER_A, groupId, body("isActive", false)).andExpect(status().isOk());
        updateOption(Persona.OWNER_A, groupId, large, body("isActive", false))
            .andExpect(problem(422, GROUP_MIN_EXCEEDS_OPTIONS));

        // Reactivating and editing an inactive option never fail.
        updateOption(Persona.OWNER_A, groupId, regular, body("isActive", false, "name", "Small"))
            .andExpect(status().isOk());
        updateOption(Persona.OWNER_A, groupId, regular, body("isActive", true)).andExpect(status().isOk());
        updateOption(Persona.OWNER_A, groupId, large, body("isActive", false)).andExpect(status().isOk());
        assertThat(count("select count(*) from modifier_options where is_active")).isEqualTo(1);

        // An optional group may lose every active option.
        updateGroup(Persona.OWNER_A, groupId, body("minSelections", 0)).andExpect(status().isOk());
        updateOption(Persona.OWNER_A, groupId, regular, body("isActive", false)).andExpect(status().isOk());
        assertThat(count("select count(*) from modifier_options where is_active")).isZero();
    }

    @Test
    void optionOfAnotherGroupInThePathIs404() throws Exception {
        JsonNode size = group(restaurantA, "Size", 0, 1, sizes());
        JsonNode extras = group(restaurantA, "Extras", 0, 1, List.of(option("Cheese", 100)));
        UUID cheese = optionIds(extras).get(0);
        UUID otherRestaurantsGroup = insertGroup(tenantA, restaurantA2, "Crust", 0, 1);
        UUID otherRestaurantsOption = insertOption(tenantA, otherRestaurantsGroup, "Thin", "0.00", 1);
        UUID otherTenantsGroup = insertGroup(tenantB, restaurantB, "Spice", 0, 1);
        UUID otherTenantsOption = insertOption(tenantB, otherTenantsGroup, "Hot", "0.00", 1);

        for (UUID optionId : List.of(cheese, otherRestaurantsOption, otherTenantsOption, UUID.randomUUID())) {
            updateOption(Persona.OWNER_A, id(size), optionId, body("name", "X"))
                .andExpect(problem(404, OPTION_NOT_FOUND));
        }
        perform(Persona.OWNER_A, json(patch(OPTION, tenantA, restaurantA, id(size), "not-a-uuid"), body("name", "X")))
            .andExpect(problem(404, OPTION_NOT_FOUND));
        // The option's own group, but under another restaurant's group id: the group is not found first.
        updateOption(Persona.OWNER_A, otherRestaurantsGroup, otherRestaurantsOption, body("name", "X"))
            .andExpect(problem(404, GROUP_NOT_FOUND));
        assertThat(count("select count(*) from modifier_options where name = 'X'")).isZero();
    }

    @Test
    void reorderOptions_FR077() throws Exception {
        JsonNode group = group(restaurantA, "Size", 0, 1, List.of(option("Regular", 0), option("Large", 250),
            body("name", "Huge", "isActive", false)));
        UUID groupId = id(group);
        List<UUID> ids = optionIds(group);
        List<UUID> reversed = List.of(ids.get(2), ids.get(1), ids.get(0));

        JsonNode reordered = json(reorderOptions(Persona.MANAGER_A1, groupId, reversed).andExpect(status().isOk()));

        assertThat(reordered.has("usedByItems")).isFalse();
        assertThat(optionIds(reordered)).containsExactlyElementsOf(reversed);
        assertThat(reordered.get("options").values().stream().map(o -> o.get("displayOrder").asInt()).toList())
            .containsExactly(1, 2, 3);
        assertThat(optionIds(getGroup(groupId))).containsExactlyElementsOf(reversed);

        // An empty list is valid for a group without options.
        UUID empty = id(group(restaurantA, "Extras", 0, 1, List.of()));
        reorderOptions(Persona.OWNER_A, empty, List.of()).andExpect(status().isOk());
    }

    @Test
    void reorderOptionsWithAWrongListIs422AndChangesNothing() throws Exception {
        JsonNode group = group(restaurantA, "Size", 0, 1, List.of(option("Regular", 0), option("Large", 250),
            option("Huge", 400)));
        UUID groupId = id(group);
        List<UUID> ids = optionIds(group);
        UUID othersOption = optionIds(group(restaurantA, "Extras", 0, 1, List.of(option("Cheese", 100)))).get(0);

        List<List<UUID>> wrong = List.of(
            List.of(ids.get(0), ids.get(1)),                              // missing
            List.of(ids.get(0), ids.get(1), ids.get(2), othersOption),    // extra: another group's option
            List.of(ids.get(0), ids.get(1), othersOption),                // another group's instead of one
            List.of(ids.get(0), ids.get(1), ids.get(1)),                  // duplicate
            List.of(ids.get(0), ids.get(1), ids.get(2), ids.get(2)),      // all, one twice
            List.of(ids.get(0), ids.get(1), UUID.randomUUID()),           // unknown
            List.of());
        for (List<UUID> orderedIds : wrong) {
            reorderOptions(Persona.OWNER_A, groupId, orderedIds).andExpect(problem(422, INVALID_ORDER));
        }
        assertThat(optionIds(getGroup(groupId))).containsExactlyElementsOf(ids);
        assertThat(jdbc.queryForList("select display_order from modifier_options where modifier_group_id = ? "
            + "order by display_order", Integer.class, groupId)).containsExactly(1, 2, 3);

        List<Object> withNull = new ArrayList<>(ids);
        withNull.set(0, null);
        reorderOptions(Persona.OWNER_A, groupId, withNull).andExpect(problem(400, VALIDATION_FAILED));
        reorderOptions(Persona.OWNER_A, groupId, List.of("not-a-uuid")).andExpect(problem(400, VALIDATION_FAILED));
        perform(Persona.OWNER_A, put(OPTION_ORDER, tenantA, restaurantA, groupId)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.orderedIds").exists());
    }

    // ------------------------------------------------------------------ audit

    @Test
    void anOptionPriceChangeIsAuditedWithOldAndNewValue_FR068_BR009() throws Exception {
        JsonNode group = group(restaurantA, "Size", 0, 1, sizes());
        UUID groupId = id(group);
        UUID large = optionIds(group).get(1);

        // Equal values (250 and 250.00), renames and (de)activation write nothing.
        updateOption(Persona.OWNER_A, groupId, large, body("additionalPrice", 250)).andExpect(status().isOk());
        updateOption(Persona.OWNER_A, groupId, large, body("additionalPrice", new BigDecimal("250.0"),
            "name", "Big", "isActive", false)).andExpect(status().isOk());
        assertThat(menuAuditCount()).isZero();

        updateOption(Persona.MANAGER_A1, groupId, large, body("additionalPrice", new BigDecimal("275.5")))
            .andExpect(status().isOk());

        assertThat(menuAuditCount()).isEqualTo(1);
        assertThat(auditCount(PRICE_CHANGED)).isEqualTo(1);
        Map<String, Object> audit = jdbc.queryForMap("select * from audit_logs where action = ?", PRICE_CHANGED);
        assertThat(audit.get("tenant_id")).isEqualTo(tenantA);
        assertThat(audit.get("actor_user_id")).isEqualTo(userId(Persona.MANAGER_A1));
        assertThat(audit.get("entity_type")).isEqualTo("MODIFIER_OPTION");
        assertThat(audit.get("entity_id")).isEqualTo(large);
        JsonNode details = auditDetails(PRICE_CHANGED);
        assertThat(details.propertyNames()).containsExactlyInAnyOrder("tenantId", "restaurantId", "groupId",
            "optionId", "oldPrice", "newPrice");
        assertThat(details.get("groupId").asString()).isEqualTo(groupId.toString());
        assertThat(details.get("optionId").asString()).isEqualTo(large.toString());
        assertThat(details.get("restaurantId").asString()).isEqualTo(restaurantA.toString());
        assertThat(details.get("oldPrice").asString()).isEqualTo("250.00");
        assertThat(details.get("newPrice").asString()).isEqualTo("275.50");
    }

    @Test
    void aRejectedDeactivationWithAPriceChangeWritesNoAudit() throws Exception {
        JsonNode group = group(restaurantA, "Size", 1, 1, List.of(option("Regular", 0)));
        updateOption(Persona.OWNER_A, id(group), optionIds(group).get(0), body("additionalPrice", 10, "isActive", false))
            .andExpect(problem(422, GROUP_MIN_EXCEEDS_OPTIONS));
        assertThat(menuAuditCount()).isZero();
        assertThat(optionRow(optionIds(group).get(0)).get("additional_price")).isEqualTo(new BigDecimal("0.00"));
    }

    // ---------------------------------------------------------------- queries

    /** NFR-011: the group list runs the same statements for 3 and for 30 groups with options. */
    @Test
    void groupListQueryCountDoesNotGrowWithTheNumberOfGroups_NFR011() throws Exception {
        for (int i = 0; i < 3; i++) {
            UUID groupId = insertGroup(tenantA, restaurantA, "Group " + i, 0, 2);
            insertOption(tenantA, groupId, "Option " + i + "a", "0.00", 1);
            insertOption(tenantA, groupId, "Option " + i + "b", "10.00", 2);
        }
        token(Persona.OWNER_A);
        perform(Persona.OWNER_A, get(GROUPS, tenantA, restaurantA)).andExpect(status().isOk());   // warm-up

        StatementCounter.reset();
        assertThat(json(perform(Persona.OWNER_A, get(GROUPS, tenantA, restaurantA))).size()).isEqualTo(3);
        int withThree = StatementCounter.count();

        for (int i = 3; i < 30; i++) {
            UUID groupId = insertGroup(tenantA, restaurantA, "Group " + i, 0, 2);
            insertOption(tenantA, groupId, "Option " + i + "a", "0.00", 1);
            insertOption(tenantA, groupId, "Option " + i + "b", "10.00", 2);
        }
        StatementCounter.reset();
        JsonNode thirty = json(perform(Persona.OWNER_A, get(GROUPS, tenantA, restaurantA)));
        int withThirty = StatementCounter.count();

        assertThat(thirty.size()).isEqualTo(30);
        assertThat(thirty.get(29).get("options").size()).isEqualTo(2);
        assertThat(withThirty).isEqualTo(withThree).isPositive().isLessThanOrEqualTo(8);
    }

    @Test
    void createWithManyOptionsInOneRequest() throws Exception {
        List<Map<String, Object>> options = new ArrayList<>();
        for (int i = 0; i < 101; i++) {
            options.add(option("Option " + i, i));
        }
        createGroup(Persona.OWNER_A, restaurantA, groupBody("Many", 0, 1, options))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.options").exists());
        JsonNode created = group(restaurantA, "Many", 0, 1, options.subList(0, 100));
        assertThat(created.get("options").size()).isEqualTo(100);
        assertThat(created.get("options").get(99).get("displayOrder").asInt()).isEqualTo(100);
    }

    @Test
    void unparseableBodyIsMalformed() throws Exception {
        perform(Persona.OWNER_A, post(GROUPS, tenantA, restaurantA).contentType(MediaType.APPLICATION_JSON).content("{"))
            .andExpect(problem(400, "MALFORMED_REQUEST"));
    }
}
