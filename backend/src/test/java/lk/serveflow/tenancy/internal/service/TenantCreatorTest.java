package lk.serveflow.tenancy.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import lk.serveflow.tenancy.internal.model.Tenant;
import lk.serveflow.tenancy.internal.repository.TenantRepository;
import org.junit.jupiter.api.Test;

/** Slug allocation logic, including losing a race for a slug that looked free. */
class TenantCreatorTest {

    private final TenantRepository tenants = mock(TenantRepository.class);
    private final TenantCreator creator = new TenantCreator(tenants, new SlugGenerator());

    @Test
    void usesBaseSlugWhenFree() {
        when(tenants.findExistingSlugs(anyCollection())).thenReturn(List.of());
        AtomicReference<String> inserted = captureInsertsSucceedingFor("perera-foods");

        Tenant tenant = creator.create("Perera Foods", "LKR", "Asia/Colombo");

        assertThat(inserted.get()).isEqualTo("perera-foods");
        assertThat(tenant.getSlug()).isEqualTo("perera-foods");
    }

    @Test
    void skipsSlugsThatAreAlreadyTaken() {
        when(tenants.findExistingSlugs(anyCollection())).thenReturn(List.of("perera-foods", "perera-foods-2"));
        captureInsertsSucceedingFor("perera-foods-3");

        assertThat(creator.create("Perera Foods", "LKR", "Asia/Colombo").getSlug()).isEqualTo("perera-foods-3");
        verify(tenants, never()).insertIfSlugFree(any(), anyString(), eq("perera-foods"), anyString(), anyString(), anyString());
    }

    @Test
    void retriesNextSuffixWhenAConcurrentInsertWinsTheSlug() {
        when(tenants.findExistingSlugs(anyCollection())).thenReturn(List.of("perera-foods"));
        // "-2" looked free but another registration inserted it first: ON CONFLICT DO NOTHING → 0 rows.
        captureInsertsSucceedingFor("perera-foods-3");

        assertThat(creator.create("Perera Foods", "LKR", "Asia/Colombo").getSlug()).isEqualTo("perera-foods-3");
        verify(tenants).insertIfSlugFree(any(), anyString(), eq("perera-foods-2"), anyString(), anyString(), anyString());
    }

    @Test
    void looksBeyondTheFirstBatch() {
        List<String> firstBatch = java.util.stream.IntStream.rangeClosed(1, TenantCreator.BATCH_SIZE)
            .mapToObj(n -> SlugGenerator.withSuffix("perera-foods", n)).toList();
        when(tenants.findExistingSlugs(anyCollection())).thenReturn(firstBatch, List.of());
        captureInsertsSucceedingFor("perera-foods-21");

        assertThat(creator.create("Perera Foods", "LKR", "Asia/Colombo").getSlug()).isEqualTo("perera-foods-21");
    }

    /** {@code insertIfSlugFree} returns 1 only for {@code winningSlug}; findById returns that tenant. */
    private AtomicReference<String> captureInsertsSucceedingFor(String winningSlug) {
        AtomicReference<String> inserted = new AtomicReference<>();
        AtomicReference<UUID> insertedId = new AtomicReference<>();
        when(tenants.insertIfSlugFree(any(), anyString(), anyString(), anyString(), anyString(), anyString()))
            .thenAnswer(inv -> {
                String slug = inv.getArgument(2);
                if (!slug.equals(winningSlug)) {
                    return 0;
                }
                inserted.set(slug);
                insertedId.set(inv.getArgument(0));
                return 1;
            });
        when(tenants.findById(any())).thenAnswer(inv ->
            inv.getArgument(0).equals(insertedId.get())
                ? Optional.of(new Tenant("Perera Foods", inserted.get()))
                : Optional.empty());
        return inserted;
    }
}
