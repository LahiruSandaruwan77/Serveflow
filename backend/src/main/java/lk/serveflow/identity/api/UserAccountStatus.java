package lk.serveflow.identity.api;

/** A user account's status as other modules see it. An INACTIVE user cannot log in (FR-008). */
public enum UserAccountStatus {
    ACTIVE,
    INACTIVE
}
