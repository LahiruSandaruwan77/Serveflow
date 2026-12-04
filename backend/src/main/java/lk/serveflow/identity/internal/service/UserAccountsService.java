package lk.serveflow.identity.internal.service;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import lk.serveflow.identity.api.EmailTakenException;
import lk.serveflow.identity.api.NewUser;
import lk.serveflow.identity.api.UserAccountStatus;
import lk.serveflow.identity.api.UserAccounts;
import lk.serveflow.identity.api.UserPlatformRole;
import lk.serveflow.identity.api.UserSummary;
import lk.serveflow.identity.internal.model.User;
import lk.serveflow.identity.internal.repository.UserRepository;
import lk.serveflow.shared.Emails;
import lk.serveflow.shared.persistence.ConstraintViolations;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class UserAccountsService implements UserAccounts {

    static final String UQ_USERS_EMAIL = "uq_users_email";

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    UserAccountsService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public boolean emailExists(String email) {
        return users.existsByEmail(Emails.normalize(email));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserSummary> findUser(UUID id) {
        return users.findById(id).map(UserAccountsService::toSummary);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserSummary> findByEmail(String email) {
        String normalized = Emails.normalize(email);
        return normalized == null ? Optional.empty() : users.findByEmail(normalized).map(UserAccountsService::toSummary);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserSummary> findUsers(Collection<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return users.findAllByIdIn(Set.copyOf(ids)).stream().map(UserAccountsService::toSummary).toList();
    }

    @Override
    public UserSummary createUser(NewUser newUser) {
        User user = new User(newUser.email(), passwordEncoder.encode(newUser.rawPassword()), newUser.fullName());
        user.setPhone(newUser.phone());
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            // Two simultaneous registrations can both pass emailExists(); the unique constraint decides.
            if (ConstraintViolations.isViolationOf(ex, UQ_USERS_EMAIL)) {
                throw new EmailTakenException();
            }
            throw ex;
        }
        return toSummary(user);
    }

    static UserSummary toSummary(User user) {
        return new UserSummary(user.getId(), user.getEmail(), user.getFullName(),
            UserAccountStatus.valueOf(user.getStatus().name()),
            UserPlatformRole.valueOf(user.getPlatformRole().name()),
            user.isMustChangePassword(), user.getPhone(), user.getLastLoginAt());
    }
}
