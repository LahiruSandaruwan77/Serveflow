package lk.serveflow.tenancy.internal.controller;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.json.JsonMapper;

/** Builds registration request bodies (issue #14 contract) and counts the rows they create. */
final class RegistrationTestSupport {

    static final String URL = "/api/v1/auth/register";
    static final String PASSWORD = "correct-horse-1";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private RegistrationTestSupport() {
    }

    /** The example from issue #14, as mutable nested maps. */
    static Map<String, Object> validRequest() {
        Map<String, Object> owner = new LinkedHashMap<>();
        owner.put("fullName", "Nimal Perera");
        owner.put("email", "nimal@example.lk");
        owner.put("password", PASSWORD);
        owner.put("phone", "+94771234567");

        Map<String, Object> business = new LinkedHashMap<>();
        business.put("name", "Perera Foods");
        business.put("currencyCode", "LKR");
        business.put("timezone", "Asia/Colombo");

        Map<String, Object> restaurant = new LinkedHashMap<>();
        restaurant.put("name", "Burger House");
        restaurant.put("description", "Smash burgers");

        Map<String, Object> branch = new LinkedHashMap<>();
        branch.put("name", "Colombo 07");
        branch.put("code", "CMB");
        branch.put("address", "12 Ward Place, Colombo 07");
        branch.put("phone", "+94112345678");
        branch.put("serviceChargeRate", 0.10);
        branch.put("taxRate", 0.18);

        Map<String, Object> request = new LinkedHashMap<>();
        request.put("owner", owner);
        request.put("business", business);
        request.put("restaurant", restaurant);
        request.put("branch", branch);
        return request;
    }

    /** Sets {@code path} (e.g. {@code "branch.code"}) to {@code value}; a {@code null} value is sent as JSON null. */
    @SuppressWarnings("unchecked")
    static Map<String, Object> with(Map<String, Object> request, String path, Object value) {
        String[] parts = path.split("\\.");
        Map<String, Object> target = request;
        for (int i = 0; i < parts.length - 1; i++) {
            target = (Map<String, Object>) target.get(parts[i]);
        }
        target.put(parts[parts.length - 1], value);
        return request;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> without(Map<String, Object> request, String path) {
        String[] parts = path.split("\\.");
        Map<String, Object> target = request;
        for (int i = 0; i < parts.length - 1; i++) {
            target = (Map<String, Object>) target.get(parts[i]);
        }
        target.remove(parts[parts.length - 1]);
        return request;
    }

    static String json(Object body) {
        return JSON.writeValueAsString(body);
    }

    static String jsonValue(String body, String field) {
        return JSON.readTree(body).get(field).asString();
    }

    static Map<String, Integer> rowCounts(JdbcTemplate jdbc) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String table : new String[] {"users", "tenants", "tenant_memberships", "restaurants", "branches", "audit_logs"}) {
            counts.put(table, jdbc.queryForObject("select count(*) from " + table, Integer.class));
        }
        return counts;
    }
}
