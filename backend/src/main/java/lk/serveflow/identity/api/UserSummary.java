package lk.serveflow.identity.api;

import java.time.Instant;
import java.util.UUID;

/**
 * A user as other modules see it. Never carries the password hash.
 *
 * @param phone       optional contact number; {@code null} when none was given
 * @param lastLoginAt time of the last successful login; {@code null} if the user never logged in
 */
public record UserSummary(
        UUID id,
        String email,
        String fullName,
        UserAccountStatus status,
        UserPlatformRole platformRole,
        boolean mustChangePassword,
        String phone,
        Instant lastLoginAt) {

    public boolean isActive() {
        return status == UserAccountStatus.ACTIVE;
    }
}
