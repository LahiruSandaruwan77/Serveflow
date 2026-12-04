-- =====================================================================
-- Serveflow - V3: password-reset links (FR-075, issue #30)
--
-- Single-use links an OWNER or MANAGER issues for a staff member. Like
-- refresh_tokens, only the SHA-256 hash of the 256-bit token is stored
-- (NFR-008); the raw value is shown once to the issuer. A link is valid
-- until expires_at (24 hours, serveflow.auth.password-reset-ttl), and is
-- dead once used_at or revoked_at is set. Issuing a new link for a user
-- revokes that user's earlier unused links.
--
-- No tenant_id: users are global (a user may belong to several tenants),
-- so this table belongs to a user, like refresh_tokens, and the
-- CONTRIBUTING.md rule for tenant-owned tables does not apply. The tenant
-- a link was issued in is recorded in the PASSWORD_RESET_ISSUED audit row.
-- =====================================================================

CREATE TABLE password_reset_tokens (
    id          uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     uuid         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash  varchar(128) NOT NULL,
    created_by  uuid         NOT NULL REFERENCES users (id),
    expires_at  timestamptz  NOT NULL,
    used_at     timestamptz,
    revoked_at  timestamptz,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT uq_password_reset_tokens_hash UNIQUE (token_hash)
);
CREATE INDEX ix_password_reset_tokens_user ON password_reset_tokens (user_id);
