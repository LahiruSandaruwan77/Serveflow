package lk.serveflow.menu.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

/** Menu items: create, read and edit (FR-022, FR-023, BR-005, BR-009, ADR-06, ADR-12, FR-068, issue #33). */
class MenuItemControllerTest extends MenuTestSupport {

    private UUID burgers;
    private UUID drinks;

    @BeforeEach
    void seedCategories() throws Exception {
        burgers = category(restaurantA, "Burgers");
        drinks = category(restaurantA, "Drinks");
    }

    private Map<String, Object> valid() {
        return body("categoryId", burgers, "name", "Classic Smash", "basePrice", new BigDecimal("1450.00"));
    }

    private static Map<String, Object> with(Map<String, Object> body, String key, Object value) {
        body.put(key, value);
        return body;
    }

    /** PostgreSQL keeps microseconds. */
    private static Instant micros(String instant) {
        return Instant.parse(instant).truncatedTo(ChronoUnit.MICROS);
    }

    private Instant storedUpdatedAt(UUID itemId) {
        return jdbc.queryForObject("select updated_at from menu_items where id = ?", Timestamp.class, itemId)
            .toInstant();
    }

    private Map<String, Object> dbRow(UUID itemId) {
        return jdbc.queryForMap("select * from menu_items where id = ?", itemId);
    }

    // ----------------------------------------------------------------- create

    @Test
    void createWithDefaults_FR022() throws Exception {
        JsonNode item = json(createItem(Persona.MANAGER_A1, restaurantA,
                body("categoryId", burgers, "name", "  Classic Smash ", "basePrice", 1450))
            .andExpect(status().isCreated()));

        assertThat(item.propertyNames()).containsExactlyInAnyOrder("id", "categoryId", "name", "description",
            "basePrice", "imageUrl", "displayOrder", "isActive", "updatedAt", "modifierGroups");
        assertThat(item.get("categoryId").asString()).isEqualTo(burgers.toString());
        assertThat(item.get("name").asString()).isEqualTo("Classic Smash");
        assertThat(item.get("description").isNull()).isTrue();
        assertThat(item.get("imageUrl").isNull()).isTrue();
        assertThat(item.get("displayOrder").asInt()).isEqualTo(1);
        assertThat(item.get("isActive").asBoolean()).isTrue();
        assertThat(item.get("modifierGroups").isArray()).isTrue();
        assertThat(item.get("modifierGroups").isEmpty()).isTrue();
        assertThat(item.get("updatedAt").isNull()).isFalse();

        Map<String, Object> row = dbRow(id(item));
        assertThat(row.get("tenant_id")).isEqualTo(tenantA);
        assertThat(row.get("restaurant_id")).isEqualTo(restaurantA);
        assertThat(row.get("base_price")).isEqualTo(new BigDecimal("1450.00"));
    }

    @Test
    void basePriceIsReturnedWithExactlyTwoDecimals_ADR06() throws Exception {
        String created = createItem(Persona.OWNER_A, restaurantA,
                body("categoryId", burgers, "name", "Smash", "basePrice", 1450))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        assertThat(created).contains("\"basePrice\":1450.00");
        UUID itemId = UUID.fromString(JSON.readTree(created).get("id").asString());

        String read = perform(Persona.OWNER_A, get(ITEM, tenantA, restaurantA, itemId))
            .andReturn().getResponse().getContentAsString();
        assertThat(read).contains("\"basePrice\":1450.00");

        // An exponent form that keeps the value exact is accepted and normalised.
        String exponent = perform(Persona.OWNER_A, post(ITEMS, tenantA, restaurantA)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"categoryId\":\"" + burgers + "\",\"name\":\"E\",\"basePrice\":1.5E3}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        assertThat(exponent).contains("\"basePrice\":1500.00");
        assertThat(json(createItem(Persona.OWNER_A, restaurantA, with(valid(), "basePrice", 0)))
            .get("basePrice").decimalValue()).isEqualByComparingTo("0");
    }

    @Test
    void invalidPricesAre400AndNeverRounded_ADR06() throws Exception {
        for (Object price : new Object[] {new BigDecimal("10.999"), -1, new BigDecimal("-0.01"), "abc",
                new BigDecimal("12345678901.00"), new BigDecimal("1E+20"), new BigDecimal("1E-5")}) {
            createItem(Persona.OWNER_A, restaurantA, with(valid(), "basePrice", price))
                .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.basePrice").exists());
        }
        createItem(Persona.OWNER_A, restaurantA, with(valid(), "basePrice", null))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.basePrice").exists());
        // The largest numeric(12,2) value fits.
        createItem(Persona.OWNER_A, restaurantA, with(valid(), "basePrice", new BigDecimal("9999999999.99")))
            .andExpect(status().isCreated());
        assertThat(count("select count(*) from menu_items")).isEqualTo(1);
    }

    @Test
    void invalidCreateFieldsAre400() throws Exception {
        createItem(Persona.OWNER_A, restaurantA, with(valid(), "name", " ")).andExpect(problem(400, VALIDATION_FAILED));
        createItem(Persona.OWNER_A, restaurantA, with(valid(), "name", "x".repeat(151)))
            .andExpect(problem(400, VALIDATION_FAILED));
        createItem(Persona.OWNER_A, restaurantA, with(valid(), "description", "x".repeat(1001)))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.description").exists());
        createItem(Persona.OWNER_A, restaurantA, with(valid(), "displayOrder", -1))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.displayOrder").exists());
        createItem(Persona.OWNER_A, restaurantA, with(valid(), "categoryId", null))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.categoryId").exists());
        createItem(Persona.OWNER_A, restaurantA, with(valid(), "categoryId", "nope"))
            .andExpect(problem(400, VALIDATION_FAILED));
        createItem(Persona.OWNER_A, restaurantA, with(valid(), "restaurantId", restaurantA2))
            .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors.restaurantId").exists());
        createItem(Persona.OWNER_A, restaurantA, with(valid(), "tenantId", tenantB))
            .andExpect(problem(400, VALIDATION_FAILED));
        createItem(Persona.OWNER_A, restaurantA, with(valid(), "modifierGroups", List.of()))
            .andExpect(problem(400, VALIDATION_FAILED));
        assertThat(count("select count(*) from menu_items")).isZero();
    }

    @Test
    void createWithAllFieldsAndOrderAppendedPerCategory() throws Exception {
        JsonNode first = item(burgers, "Smash", "1450");
        JsonNode second = item(burgers, "Double", "1950");
        JsonNode firstDrink = item(drinks, "Cola", "300");
        assertThat(first.get("displayOrder").asInt()).isEqualTo(1);
        assertThat(second.get("displayOrder").asInt()).isEqualTo(2);
        assertThat(firstDrink.get("displayOrder").asInt()).isEqualTo(1);

        JsonNode given = json(createItem(Persona.OWNER_A, restaurantA, body("categoryId", burgers, "name", "Veg",
            "description", "  Grilled halloumi  ", "basePrice", 1200, "imageUrl", null, "displayOrder", 10,
            "isActive", false)).andExpect(status().isCreated()));
        assertThat(given.get("displayOrder").asInt()).isEqualTo(10);
        assertThat(given.get("description").asString()).isEqualTo("Grilled halloumi");
        assertThat(given.get("isActive").asBoolean()).isFalse();
        assertThat(item(burgers, "Next", "100").get("displayOrder").asInt()).isEqualTo(11);

        assertThat(json(createItem(Persona.OWNER_A, restaurantA, with(valid(), "description", "   ")))
            .get("description").isNull()).isTrue();
    }

    @Test
    void categoryOfAnotherRestaurantOrTenantIs422NeverServerError_BR005() throws Exception {
        UUID pizzas = category(restaurantA2, "Pizzas");
        UUID otherTenants = insertCategory(tenantB, restaurantB, "Rice", 1);

        for (UUID category : new UUID[] {pizzas, otherTenants, UUID.randomUUID()}) {
            createItem(Persona.OWNER_A, restaurantA, with(valid(), "categoryId", category))
                .andExpect(problem(422, CATEGORY_NOT_FOUND));
        }
        JsonNode item = item(burgers, "Smash", "1450");
        for (UUID category : new UUID[] {pizzas, otherTenants, UUID.randomUUID()}) {
            updateItem(Persona.OWNER_A, id(item), body("categoryId", category))
                .andExpect(problem(422, CATEGORY_NOT_FOUND));
        }
        assertThat(dbRow(id(item)).get("category_id")).isEqualTo(burgers);
        assertThat(count("select count(*) from menu_items")).isEqualTo(1);
    }

    @Test
    void imageUrlOnlyAcceptsNullForNow() throws Exception {
        createItem(Persona.OWNER_A, restaurantA, with(valid(), "imageUrl", "https://cdn.example.lk/smash.jpg"))
            .andExpect(problem(422, INVALID_IMAGE_URL));
        createItem(Persona.OWNER_A, restaurantA, with(valid(), "imageUrl", ""))
            .andExpect(problem(422, INVALID_IMAGE_URL));
        JsonNode item = item(burgers, "Smash", "1450");
        updateItem(Persona.OWNER_A, id(item), body("imageUrl", "https://cdn.example.lk/x.jpg"))
            .andExpect(problem(422, INVALID_IMAGE_URL));

        // null clears a URL stored earlier (e.g. by image upload later).
        jdbc.update("update menu_items set image_url = 'https://cdn.example.lk/old.jpg' where id = ?", id(item));
        assertThat(json(updateItem(Persona.OWNER_A, id(item), body("imageUrl", null)).andExpect(status().isOk()))
            .get("imageUrl").isNull()).isTrue();
        assertThat(dbRow(id(item)).get("image_url")).isNull();
    }

    // ------------------------------------------------------------------- read

    @Test
    void getReturnsTheItemAnd404ForAnotherRestaurantsOrTenantsItem() throws Exception {
        JsonNode item = item(burgers, "Smash", "1450");
        perform(Persona.OWNER_A, get(ITEM, tenantA, restaurantA, id(item))).andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Smash"));

        // The same item under tenant A's other restaurant is not found.
        perform(Persona.OWNER_A, get(ITEM, tenantA, restaurantA2, id(item))).andExpect(problem(404, ITEM_NOT_FOUND));
        UUID rice = insertCategory(tenantB, restaurantB, "Rice", 1);
        UUID otherTenants = insertItem(tenantB, restaurantB, rice, "Kottu", "900", 1);
        perform(Persona.OWNER_A, get(ITEM, tenantA, restaurantA, otherTenants)).andExpect(problem(404, ITEM_NOT_FOUND));
        perform(Persona.OWNER_A, get(ITEM, tenantA, restaurantA, UUID.randomUUID()))
            .andExpect(problem(404, ITEM_NOT_FOUND));
        perform(Persona.OWNER_A, get(ITEM, tenantA, restaurantA, "x")).andExpect(problem(404, ITEM_NOT_FOUND));
        updateItem(Persona.OWNER_A, otherTenants, body("name", "Mine")).andExpect(problem(404, ITEM_NOT_FOUND));
        performJson(Persona.OWNER_A, patch(ITEM, tenantA, restaurantA2, id(item)), body("name", "Mine")).andExpect(problem(404, ITEM_NOT_FOUND));
        assertThat(jdbc.queryForObject("select name from menu_items where id = ?", String.class, otherTenants))
            .isEqualTo("Kottu");
    }

    // ------------------------------------------------------------------ patch

    @Test
    void patchEditsFieldsAndClearsDescription_FR023() throws Exception {
        JsonNode item = item(burgers, "Smash", "1450");
        JsonNode edited = json(updateItem(Persona.MANAGER_A1, id(item), body("name", " Double Smash ",
            "description", "Two patties", "displayOrder", 5)).andExpect(status().isOk()));
        assertThat(edited.get("name").asString()).isEqualTo("Double Smash");
        assertThat(edited.get("description").asString()).isEqualTo("Two patties");
        assertThat(edited.get("displayOrder").asInt()).isEqualTo(5);
        assertThat(edited.get("basePrice").decimalValue()).isEqualByComparingTo("1450");
        assertThat(edited.get("categoryId").asString()).isEqualTo(burgers.toString());

        assertThat(json(updateItem(Persona.OWNER_A, id(item), body("description", null))).get("description").isNull())
            .isTrue();
        assertThat(dbRow(id(item)).get("description")).isNull();
    }

    @Test
    void explicitNullForAFieldThatCannotBeClearedIs400() throws Exception {
        JsonNode item = item(burgers, "Smash", "1450");
        for (String field : new String[] {"basePrice", "categoryId", "name", "isActive", "displayOrder"}) {
            updateItem(Persona.OWNER_A, id(item), body(field, null))
                .andExpect(problem(400, VALIDATION_FAILED)).andExpect(jsonPath("$.errors." + field).exists());
        }
        updateItem(Persona.OWNER_A, id(item), body("basePrice", new BigDecimal("10.999")))
            .andExpect(problem(400, VALIDATION_FAILED));
        updateItem(Persona.OWNER_A, id(item), body("basePrice", -1)).andExpect(problem(400, VALIDATION_FAILED));
        updateItem(Persona.OWNER_A, id(item), body("displayOrder", -1)).andExpect(problem(400, VALIDATION_FAILED));
        updateItem(Persona.OWNER_A, id(item), body("restaurantId", restaurantA2)).andExpect(problem(400, VALIDATION_FAILED));
        assertThat(dbRow(id(item)).get("name")).isEqualTo("Smash");
    }

    @Test
    void movingToAnotherCategoryPutsTheItemAtItsEnd() throws Exception {
        item(drinks, "Cola", "300");
        item(drinks, "Lime", "350");
        JsonNode smash = item(burgers, "Smash", "1450");

        JsonNode moved = json(updateItem(Persona.OWNER_A, id(smash), body("categoryId", drinks)).andExpect(status().isOk()));
        assertThat(moved.get("categoryId").asString()).isEqualTo(drinks.toString());
        assertThat(moved.get("displayOrder").asInt()).isEqualTo(3);

        JsonNode back = json(updateItem(Persona.OWNER_A, id(smash), body("categoryId", burgers, "displayOrder", 7)));
        assertThat(back.get("categoryId").asString()).isEqualTo(burgers.toString());
        assertThat(back.get("displayOrder").asInt()).isEqualTo(7);
        // The other items were not shifted.
        assertThat(jdbc.queryForList("select display_order from menu_items where category_id = ? order by 1",
            Integer.class, drinks)).containsExactly(1, 2);
    }

    @Test
    void deactivatingAnItemAndACategoryAreIndependent() throws Exception {
        JsonNode smash = item(burgers, "Smash", "1450");
        assertThat(json(updateItem(Persona.OWNER_A, id(smash), body("isActive", false))).get("isActive").asBoolean())
            .isFalse();
        updateCategory(Persona.OWNER_A, burgers, body("isActive", true)).andExpect(status().isOk());
        updateCategory(Persona.OWNER_A, burgers, body("isActive", false)).andExpect(status().isOk());
        assertThat(json(updateItem(Persona.OWNER_A, id(smash), body("isActive", true))).get("isActive").asBoolean())
            .isTrue();
        assertThat(categories(restaurantA).get(0).get("isActive").asBoolean()).isFalse();
        assertThat(count("select count(*) from menu_items")).isEqualTo(1);   // nothing deleted (ADR-12)
    }

    @Test
    void noOpPatchChangesNeitherUpdatedAtNorAudit() throws Exception {
        JsonNode smash = item(burgers, "Smash", "10.00");
        Instant before = storedUpdatedAt(id(smash));

        JsonNode same = json(updateItem(Persona.OWNER_A, id(smash), body("name", "Smash", "categoryId", burgers,
            "basePrice", new BigDecimal("10.0"), "displayOrder", 1, "isActive", true, "description", null,
            "imageUrl", null)).andExpect(status().isOk()));
        updateItem(Persona.OWNER_A, id(smash), body()).andExpect(status().isOk());

        assertThat(micros(same.get("updatedAt").asString())).isEqualTo(before);
        assertThat(storedUpdatedAt(id(smash))).isEqualTo(before);
        assertThat(menuAuditCount()).isZero();
    }

    @Test
    void aRealChangeMovesUpdatedAt() throws Exception {
        JsonNode smash = item(burgers, "Smash", "10.00");
        Instant before = storedUpdatedAt(id(smash));
        Thread.sleep(5);
        JsonNode renamed = json(updateItem(Persona.OWNER_A, id(smash), body("name", "Smash 2")));
        assertThat(micros(renamed.get("updatedAt").asString())).isAfter(before);
        assertThat(storedUpdatedAt(id(smash)))
            .isCloseTo(Instant.parse(renamed.get("updatedAt").asString()), within(1, ChronoUnit.MICROS));
    }

    // ------------------------------------------------------------------ audit

    @Test
    void priceChangeIsAuditedWithOldAndNewPrice_FR068() throws Exception {
        JsonNode smash = item(burgers, "Smash", "1450");
        assertThat(menuAuditCount()).isZero();   // create is not audited

        JsonNode changed = json(updateItem(Persona.MANAGER_A1, id(smash), body("basePrice", 1500.5))
            .andExpect(status().isOk()));
        assertThat(changed.get("basePrice").decimalValue()).isEqualByComparingTo("1500.50");

        assertThat(auditCount(PRICE_CHANGED)).isEqualTo(1);
        JsonNode details = auditDetails(PRICE_CHANGED);
        assertThat(details.propertyNames()).containsExactlyInAnyOrder("tenantId", "restaurantId", "itemId",
            "oldPrice", "newPrice");
        assertThat(details.get("tenantId").asString()).isEqualTo(tenantA.toString());
        assertThat(details.get("restaurantId").asString()).isEqualTo(restaurantA.toString());
        assertThat(details.get("itemId").asString()).isEqualTo(id(smash).toString());
        assertThat(details.get("oldPrice").asString()).isEqualTo("1450.00");
        assertThat(details.get("newPrice").asString()).isEqualTo("1500.50");
        Map<String, Object> row = jdbc.queryForMap(
            "select tenant_id, actor_user_id, entity_type, entity_id from audit_logs where action = ?", PRICE_CHANGED);
        assertThat(row.get("tenant_id")).isEqualTo(tenantA);
        assertThat(row.get("actor_user_id")).isEqualTo(userId(Persona.MANAGER_A1));
        assertThat(row.get("entity_type")).isEqualTo("MENU_ITEM");
        assertThat(row.get("entity_id")).isEqualTo(id(smash));
    }

    @Test
    void noAuditForAnEqualPriceOrForOtherFields() throws Exception {
        JsonNode smash = item(burgers, "Smash", "10.00");
        updateItem(Persona.OWNER_A, id(smash), body("basePrice", new BigDecimal("10.0"))).andExpect(status().isOk());
        updateItem(Persona.OWNER_A, id(smash), body("basePrice", 10)).andExpect(status().isOk());
        updateItem(Persona.OWNER_A, id(smash), body("name", "Smash 2", "description", "d", "displayOrder", 4,
            "isActive", false, "categoryId", drinks)).andExpect(status().isOk());
        assertThat(menuAuditCount()).isZero();

        // A rejected request writes nothing either.
        updateItem(Persona.OWNER_A, id(smash), body("basePrice", 20, "imageUrl", "https://x"))
            .andExpect(problem(422, INVALID_IMAGE_URL));
        assertThat(menuAuditCount()).isZero();
        assertThat(dbRow(id(smash)).get("base_price")).isEqualTo(new BigDecimal("10.00"));
    }

    @Test
    void auditRowsHoldNoSecretsOrImageUrls_NFR008() throws Exception {
        JsonNode smash = item(burgers, "Smash", "10.00");
        updateItem(Persona.OWNER_A, id(smash), body("basePrice", 12)).andExpect(status().isOk());
        String details = jdbc.queryForObject("select details::text from audit_logs where action not like 'LOGIN%'", String.class);
        assertThat(details).doesNotContainIgnoringCase("password").doesNotContainIgnoringCase("token")
            .doesNotContainIgnoringCase("hash").doesNotContainIgnoringCase("http").doesNotContainIgnoringCase("image");
    }
}
