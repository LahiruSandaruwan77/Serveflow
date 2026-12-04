package lk.serveflow.tenancy.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import lk.serveflow.identity.api.UserAccounts;
import lk.serveflow.tenancy.api.InvitationNotifier;
import lk.serveflow.tenancy.api.IssuedInvitation;
import lk.serveflow.tenancy.api.TenantRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/**
 * Invitation delivery after commit (FR-074, SRS 5.5, D8) and an account appearing while an anonymous
 * accept runs (issue #31). Uses its own application context, with a mock {@link InvitationNotifier}
 * and a spy on {@link UserAccounts}.
 */
@ExtendWith(OutputCaptureExtension.class)
class InvitationSideEffectsTest extends InvitationTestSupport {

    @MockitoBean
    InvitationNotifier notifier;

    @MockitoSpyBean
    UserAccounts userAccounts;

    @Test
    void notifierGetsTheLinkAfterCommit() throws Exception {
        List<Integer> rowsVisibleOutsideTheTransaction = new ArrayList<>();
        doAnswer(call -> {
            IssuedInvitation issued = call.getArgument(0);
            // JdbcTemplate uses its own connection: the row is only visible once committed.
            rowsVisibleOutsideTheTransaction.add(count("select count(*) from user_invitations where id = ?",
                issued.invitationId()));
            return null;
        }).when(notifier).invitationIssued(any());

        Issued issued = issuedCashier(KAMAL);

        ArgumentCaptor<IssuedInvitation> captor = ArgumentCaptor.forClass(IssuedInvitation.class);
        verify(notifier).invitationIssued(captor.capture());
        IssuedInvitation notice = captor.getValue();
        assertThat(notice.invitationId()).isEqualTo(issued.id());
        assertThat(notice.tenantId()).isEqualTo(tenantA);
        assertThat(notice.tenantName()).isEqualTo("Perera Foods");
        assertThat(notice.email()).isEqualTo(KAMAL);
        assertThat(notice.role()).isEqualTo(TenantRole.CASHIER);
        assertThat(notice.inviteUrl()).isEqualTo(issued.inviteUrl());
        assertThat(notice.toString()).doesNotContain(issued.token());
        assertThat(rowsVisibleOutsideTheTransaction).containsExactly(1);

        perform(Persona.OWNER_A, post(RESEND, tenantA, issued.id())).andExpect(status().isCreated());
        verify(notifier, times(2)).invitationIssued(any());
    }

    @Test
    void notifierIsNotCalledWhenNothingWasIssued() throws Exception {
        issue(Persona.OWNER_A, invite(Persona.CASHIER_A1.email, "CASHIER", branchA1))
            .andExpect(problem(409, "ALREADY_A_MEMBER"));
        issuedCashier(KAMAL);
        issue(Persona.OWNER_A, invite(KAMAL, "CASHIER", branchA1)).andExpect(problem(409, "INVITATION_PENDING"));

        verify(notifier, times(1)).invitationIssued(any());
    }

    @Test
    void aFailingNotifierNeverFailsTheRequestNorLeaksTheLink(CapturedOutput output) throws Exception {
        doAnswer(call -> {
            throw new IllegalStateException("SMTP refused " + ((IssuedInvitation) call.getArgument(0)).inviteUrl());
        }).when(notifier).invitationIssued(any());

        Issued issued = issuedCashier(KAMAL);

        assertThat(storedStatus(issued.id())).isEqualTo("PENDING");
        assertThat(auditCount(ISSUED)).isEqualTo(1);
        assertThat(output.getAll()).contains("Invitation notifier failed for invitation " + issued.id())
            .doesNotContain(issued.token());
    }

    /** {@code emailExists} said no, then {@code createUser} hit {@code uq_users_email}: 409, nothing changed. */
    @Test
    void accountCreatedConcurrentlyIs409AndNothingChanges() throws Exception {
        Issued issued = issuedCashier(KAMAL);
        UUID other = createUser(KAMAL);   // "another request" created the account
        doAnswer(call -> false).when(userAccounts).emailExists(anyString());

        acceptAnonymously(issued.token(), newAccount()).andExpect(problem(409, "ACCOUNT_EXISTS_LOGIN_REQUIRED"));

        assertThat(storedStatus(issued.id())).isEqualTo("PENDING");
        assertThat(count("select count(*) from users where email = ?", KAMAL)).isEqualTo(1);
        assertThat(count("select count(*) from tenant_memberships where user_id = ?", other)).isZero();
        assertThat(auditCount(ACCEPTED)).isZero();
        assertThat(passwordMatches(PASSWORD, storedPasswordHash(other))).isTrue();
    }
}
