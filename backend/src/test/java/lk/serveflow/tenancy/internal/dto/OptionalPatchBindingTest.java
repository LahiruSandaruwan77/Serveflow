package lk.serveflow.tenancy.internal.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * PATCH bodies use {@code Optional} record components to tell an absent field from an explicit
 * {@code null} (issue #29). This pins down how Jackson 3 ({@code tools.jackson}) and Hibernate
 * Validator treat them, so a library upgrade that changes it fails here first:
 *
 * <p>Jackson 3 turns an absent {@code Optional} creator property into {@code Optional.empty()} by
 * default, the same as an explicit {@code null}. {@code application.yml} enables
 * {@link DeserializationFeature#USE_NULL_FOR_MISSING_REFERENCE_VALUES}, so that:
 *
 * <ul>
 *   <li>absent → Java {@code null}: no change, and no container-element constraint is checked;</li>
 *   <li>{@code null} → {@code Optional.empty()}: clear the value, or fail {@code @NotBlank} /
 *       {@code @NotNull} on a field that may not be cleared;</li>
 *   <li>a value → {@code Optional.of(value)}, validated by the constraints on the type argument,
 *       with the violation path being the field name (e.g. {@code phone}).</li>
 * </ul>
 */
class OptionalPatchBindingTest {

    record Probe(Optional<@Size(max = 5) String> phone, Optional<@NotBlank @Size(max = 5) String> name) {
    }

    /** As configured in {@code application.yml}; {@code BranchSettingsControllerTest} checks the real mapper over HTTP. */
    private static final JsonMapper JSON = JsonMapper.builder()
        .enable(DeserializationFeature.USE_NULL_FOR_MISSING_REFERENCE_VALUES)
        .build();
    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @Test
    void withoutTheFeatureAbsentAndNullCannotBeToldApart() {
        Probe probe = JsonMapper.builder().build().readValue("{}", Probe.class);

        assertThat(probe.phone()).isEmpty();
    }

    @Test
    void absentFieldIsJavaNull() {
        Probe probe = JSON.readValue("{}", Probe.class);

        assertThat(probe.phone()).isNull();
        assertThat(probe.name()).isNull();
        assertThat(validator.validate(probe)).isEmpty();
    }

    @Test
    void explicitNullIsEmptyOptional() {
        Probe probe = JSON.readValue("{\"phone\": null}", Probe.class);

        assertThat(probe.phone()).isEmpty();
        assertThat(probe.name()).isNull();
        assertThat(validator.validate(probe)).isEmpty();
    }

    @Test
    void valueIsPresentOptional() {
        Probe probe = JSON.readValue("{\"phone\": \"123\", \"name\": \"Ann\"}", Probe.class);

        assertThat(probe.phone()).contains("123");
        assertThat(probe.name()).contains("Ann");
        assertThat(validator.validate(probe)).isEmpty();
    }

    @Test
    void constraintsOnTheTypeArgumentReportTheFieldPath() {
        Probe probe = JSON.readValue("{\"phone\": \"123456\", \"name\": null}", Probe.class);

        Set<String> paths = validator.validate(probe).stream()
            .map(ConstraintViolation::getPropertyPath)
            .map(path -> path.iterator().next().getName())
            .collect(Collectors.toSet());
        assertThat(paths).containsExactlyInAnyOrder("phone", "name");
    }
}
