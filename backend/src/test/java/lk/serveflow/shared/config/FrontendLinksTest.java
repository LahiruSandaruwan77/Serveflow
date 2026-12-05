package lk.serveflow.shared.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.Test;

/** {@link FrontendLinks} (FR-074, issue #31; FR-075, issue #32). */
class FrontendLinksTest {

    private static FrontendLinks links(String base) {
        return new FrontendLinks(new ServeflowProperties(null, null, base,
            new ServeflowProperties.Invitations(Duration.ofHours(72))));
    }

    @Test
    void buildsTheInvitationLink() {
        assertThat(links("https://app.serveflow.lk").invitation("AbC_-1")).isEqualTo("https://app.serveflow.lk/invitations/AbC_-1");
        assertThat(links(" http://localhost:3000// ").invitation("t")).isEqualTo("http://localhost:3000/invitations/t");
        assertThat(links("https://example.lk/serveflow/").invitation("t")).isEqualTo("https://example.lk/serveflow/invitations/t");
    }

    @Test
    void buildsThePasswordResetLink_FR075() {
        assertThat(links("https://app.serveflow.lk").passwordReset("XyZ_-9"))
            .isEqualTo("https://app.serveflow.lk/reset-password/XyZ_-9");
        assertThat(links(" http://localhost:3000/ ").passwordReset("t")).isEqualTo("http://localhost:3000/reset-password/t");
        assertThatThrownBy(() -> links("https://app.serveflow.lk").passwordReset(null))
            .isInstanceOf(NullPointerException.class);
    }

    @Test
    void refusesToStartWithoutAnAbsoluteHttpUrl() {
        for (String bad : new String[] {null, "", "  ", "app.serveflow.lk", "/invitations", "ftp://example.lk",
                "javascript:alert(1)", "https://", "https://example.lk/?x=1", "https://example.lk/#x", "http://bad host"}) {
            assertThatThrownBy(() -> links(bad)).as(String.valueOf(bad))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FRONTEND_BASE_URL");
        }
    }
}
