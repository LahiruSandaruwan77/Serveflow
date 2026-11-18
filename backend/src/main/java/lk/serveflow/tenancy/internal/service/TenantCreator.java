package lk.serveflow.tenancy.internal.service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import lk.serveflow.tenancy.internal.model.Tenant;
import lk.serveflow.tenancy.internal.model.TenantStatus;
import lk.serveflow.tenancy.internal.repository.TenantRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates a tenant with a unique slug (FR-010): the base slug from {@link SlugGenerator}, or on
 * collision {@code base-2}, {@code base-3}, … Free candidates are looked up in batches, then
 * inserted with {@code ON CONFLICT DO NOTHING}; if a concurrent registration took the slug in
 * between, the next candidate is tried. The surrounding transaction stays usable throughout.
 */
@Component
class TenantCreator {

    static final int BATCH_SIZE = 20;
    static final int MAX_SUFFIX = 1000;

    private final TenantRepository tenants;
    private final SlugGenerator slugGenerator;

    TenantCreator(TenantRepository tenants, SlugGenerator slugGenerator) {
        this.tenants = tenants;
        this.slugGenerator = slugGenerator;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    Tenant create(String name, String currencyCode, String timezone) {
        String base = slugGenerator.slugify(name);
        for (int first = 1; first <= MAX_SUFFIX; first += BATCH_SIZE) {
            List<String> candidates = IntStream.range(first, Math.min(first + BATCH_SIZE, MAX_SUFFIX + 1))
                .mapToObj(n -> SlugGenerator.withSuffix(base, n))
                .toList();
            Set<String> taken = new HashSet<>(tenants.findExistingSlugs(candidates));
            for (String slug : candidates) {
                if (taken.contains(slug)) {
                    continue;
                }
                UUID id = UUID.randomUUID();
                if (tenants.insertIfSlugFree(id, name, slug, TenantStatus.ACTIVE.name(), currencyCode, timezone) == 1) {
                    return tenants.findById(id).orElseThrow();
                }
                // Lost a race for this slug: try the next one.
            }
        }
        throw new IllegalStateException("No free tenant slug for base '" + base + "'");
    }
}
