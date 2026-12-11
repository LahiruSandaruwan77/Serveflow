package lk.serveflow.tenancy.internal.repository;

import java.util.UUID;

import lk.serveflow.tenancy.internal.model.BranchStatus;

/** A row of {@link BranchRepository#findScope}: a branch's restaurant and status, without the entity. */
public record BranchScope(UUID id, UUID restaurantId, BranchStatus status) {
}
