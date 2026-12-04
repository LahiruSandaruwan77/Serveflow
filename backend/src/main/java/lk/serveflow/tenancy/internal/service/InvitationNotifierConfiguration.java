package lk.serveflow.tenancy.internal.service;

import lk.serveflow.tenancy.api.InvitationNotifier;
import lk.serveflow.tenancy.api.IssuedInvitation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Registers the default {@link InvitationNotifier} until email delivery is configured (decision D8,
 * SRS 5.5): it logs who was invited, never the link or token. As with
 * {@code OrderActivityConfiguration}, a component-scanned implementation always wins.
 */
@Configuration(proxyBeanMethods = false)
class InvitationNotifierConfiguration {

    @Bean
    @ConditionalOnMissingBean(InvitationNotifier.class)
    InvitationNotifier loggingInvitationNotifier() {
        return new LoggingInvitationNotifier();
    }

    /** Logs the recipient and role only (D8); the inviter shares the link from the API response. */
    static final class LoggingInvitationNotifier implements InvitationNotifier {

        private static final Logger log = LoggerFactory.getLogger(LoggingInvitationNotifier.class);

        @Override
        public void invitationIssued(IssuedInvitation invitation) {
            log.info("Invitation {} issued to {} as {} in tenant {}; email delivery is not configured, "
                    + "so the inviter shares the link", invitation.invitationId(), invitation.email(),
                invitation.role(), invitation.tenantId());
        }
    }
}
