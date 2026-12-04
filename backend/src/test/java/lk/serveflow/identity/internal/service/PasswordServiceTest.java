package lk.serveflow.identity.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import lk.serveflow.MutableClock;
import lk.serveflow.audit.api.AuditLog;
import lk.serveflow.identity.internal.exception.ResetLinkInvalidException;
import lk.serveflow.identity.internal.exception.TooManyAttemptsException;
import lk.serveflow.identity.internal.model.PasswordResetToken;
import lk.serveflow.identity.internal.model.User;
import lk.serveflow.identity.internal.repository.PasswordResetTokenRepository;
import lk.serveflow.identity.internal.repository.RefreshTokenRepository;
import lk.serveflow.identity.internal.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Paths HTTP tests cannot observe directly: a locked password change is refused before BCrypt runs,
 * and an invalid reset link never costs a BCrypt hash (FR-071, FR-075, NFR-029).
 */
class PasswordServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private final UserRepository users = mock(UserRepository.class);
    private final PasswordResetTokenRepository resetLinks = mock(PasswordResetTokenRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
    private final MutableClock clock = new MutableClock(NOW);
    private final LoginThrottle throttle = new LoginThrottle(clock);
    private final PasswordService service = new PasswordService(users, mock(RefreshTokenRepository.class), resetLinks,
        mock(RefreshTokens.class), mock(AccessTokenIssuer.class), throttle, passwordEncoder, mock(AuditLog.class),
        transactionManager, clock);

    @Test
    void lockedChangeIsRefusedBeforeThePasswordIsChecked_NFR029() {
        User user = new User("nimal@example.lk", "$2a$12$hash", "Nimal Perera");
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
        for (int i = 0; i < LoginThrottle.MAX_FAILURES; i++) {
            throttle.recordFailure(PasswordService.THROTTLE_KEY_PREFIX + user.getId());
        }

        assertThatThrownBy(() -> service.changePassword(user.getId(), "current-password", "new-password-1", null, null))
            .isInstanceOf(TooManyAttemptsException.class);
        verify(passwordEncoder, never()).matches(any(), any());
        verifyNoInteractions(transactionManager);
    }

    @Test
    void changeThrottleKeysNeverCollideWithLoginEmails() {
        UUID userId = UUID.randomUUID();
        for (int i = 0; i < LoginThrottle.MAX_FAILURES; i++) {
            throttle.recordFailure(PasswordService.THROTTLE_KEY_PREFIX + userId);
        }

        assertThat(throttle.lockedFor(PasswordService.THROTTLE_KEY_PREFIX + userId)).isPresent();
        assertThat(throttle.lockedFor(userId.toString())).isEmpty();
    }

    @Test
    void malformedUnknownAndDeadLinksNeverRunBCrypt_FR075() {
        String unknown = "A".repeat(43);
        String expired = "B".repeat(43);
        when(resetLinks.findByTokenHash(RefreshTokens.hash(unknown))).thenReturn(Optional.empty());
        when(resetLinks.findByTokenHash(RefreshTokens.hash(expired))).thenReturn(Optional.of(
            new PasswordResetToken(UUID.randomUUID(), RefreshTokens.hash(expired), UUID.randomUUID(), NOW)));

        for (String token : new String[] {null, "", "not-a-token", unknown, expired}) {
            assertThatThrownBy(() -> service.redeemResetLink(token, "new-password-1", null))
                .isInstanceOf(ResetLinkInvalidException.class);
        }
        verify(passwordEncoder, never()).encode(any());
        verifyNoInteractions(transactionManager);
    }
}
