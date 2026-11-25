package lk.serveflow.shared.persistence;

import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Transient;
import org.hibernate.Hibernate;
import org.springframework.data.domain.Persistable;

/**
 * Base for entities with an application-assigned UUID primary key.
 *
 * <p>The id is assigned when the entity is constructed, so Spring Data cannot tell new from
 * existing entities by a {@code null} id. {@link Persistable#isNew()} is backed by a transient
 * flag that starts {@code true} and is cleared once the entity is persisted or loaded, so
 * {@code save()} on a new entity calls {@code persist} (one INSERT) instead of {@code merge}
 * (a SELECT first, and a copy returned).
 *
 * <p>Equality is based on the id only.
 */
@MappedSuperclass
public abstract class BaseEntity implements Persistable<UUID> {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Transient
    private boolean isNew = true;

    /** For JPA only. */
    protected BaseEntity() {
    }

    protected BaseEntity(UUID id) {
        this.id = Objects.requireNonNull(id, "id");
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    @PostPersist
    @PostLoad
    void markNotNew() {
        this.isNew = false;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof BaseEntity other) || Hibernate.getClass(this) != Hibernate.getClass(other)) {
            return false;
        }
        return getId() != null && getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(getId());
    }
}
