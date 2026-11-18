package lk.serveflow.identity.internal.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import lk.serveflow.MutableClock;
import lk.serveflow.audit.api.AuditLog;
import lk.serveflow.identity.internal.exception.InvalidCredentialsException;
import lk.serveflow.identity.internal.exception.TooManyAttemptsException;
import lk.serveflow.identity.internal.repository.RefreshTokenRepository;
import lk.serveflow.identity.internal.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Login paths that HTTP tests cannot observe directly: an unknown email still runs BCrypt (similar
 * timing, FR-003), and a locked email is refused before any password check (NFR-029).
 */
class AuthServiceTest {

    private static final String DUMMY_HASH = "$2a$12$dummy";

    private final UserRepository users = mock(UserRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
    private final LoginThrottle throttle = new LoginThrottle(clock);
    private AuthService service;

    @BeforeEach
    void setUp() {
        when(passwordEncoder.encode(anyString())).thenReturn(DUMMY_HASH);
        service = new AuthService(users, mock(RefreshTokenRepository.class), mock(RefreshTokens.class),
            mock(AccessTokenIssuer.class), throttle, passwordEncoder, mock(AuditLog.class),
            mock(PlatformTransactionManager.class), clock);
    }

    @Test
    void unknownEmailIsCheckedAgainstTheDummyHash_FR003() {
        when(users.findByEmail("nobody@example.lk")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(" Nobody@Example.lk", "some-password", null, null))
            .isInstanceOf(InvalidCredentialsException.class);
        verify(passwordEncoder).matches("some-password", DUMMY_HASH);
    }

    @Test
    void lockedEmailIsRefusedBeforeThePasswordIsChecked_NFR029() {
        for (int i = 0; i < LoginThrottle.MAX_FAILURES; i++) {
            throttle.recordFailure("nimal@example.lk");
        }

        assertThatThrownBy(() -> service.login("nimal@example.lk", "correct-password", null, null))
            .isInstanceOf(TooManyAttemptsException.class);
        verify(users, never()).findByEmail(any());
        verify(passwordEncoder, never()).matches(any(), any());
    }
}
