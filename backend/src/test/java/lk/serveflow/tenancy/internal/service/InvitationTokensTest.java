package lk.serveflow.tenancy.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Base64;
import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** Invitation token format and hashing (FR-074, issue #31). */
class InvitationTokensTest {

    @Test
    void rawTokenIs256RandomBitsInBase64UrlWithoutPadding() {
        String raw = InvitationTokens.newRawToken();
        assertThat(raw).hasSize(43).matches("[A-Za-z0-9_-]+");
        assertThat(Base64.getUrlDecoder().decode(raw)).hasSize(32);
        assertThat(InvitationTokens.isWellFormed(raw)).isTrue();

        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            assertThat(seen.add(InvitationTokens.newRawToken())).isTrue();
        }
    }

    @Test
    void hashIsLowerCaseHexSha256() {
        assertThat(InvitationTokens.hash("abc"))
            .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void rejectsValuesThatCannotBeOurTokens() {
        assertThat(InvitationTokens.isWellFormed(null)).isFalse();
        assertThat(InvitationTokens.isWellFormed("")).isFalse();
        assertThat(InvitationTokens.isWellFormed("A".repeat(42))).isFalse();
        assertThat(InvitationTokens.isWellFormed("A".repeat(44))).isFalse();
        assertThat(InvitationTokens.isWellFormed("A".repeat(42) + "=")).isFalse();
        assertThat(InvitationTokens.isWellFormed("A".repeat(42) + "/")).isFalse();
        assertThat(InvitationTokens.isWellFormed("A".repeat(43))).isTrue();
    }
}
