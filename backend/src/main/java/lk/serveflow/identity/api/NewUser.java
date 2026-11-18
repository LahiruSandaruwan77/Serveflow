package lk.serveflow.identity.api;

import java.util.Objects;

/** Input for {@link UserAccounts#createUser}. {@link #toString()} never includes the password. */
public record NewUser(String email, String rawPassword, String fullName, String phone) {

    public NewUser {
        Objects.requireNonNull(email, "email");
        Objects.requireNonNull(rawPassword, "rawPassword");
        Objects.requireNonNull(fullName, "fullName");
    }

    @Override
    public String toString() {
        return "NewUser[email=" + email + ", rawPassword=[REDACTED], fullName=" + fullName
            + ", phone=" + phone + "]";
    }
}
