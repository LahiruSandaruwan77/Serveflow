package lk.serveflow.shared.persistence;

import org.hibernate.exception.ConstraintViolationException;

/** Identifies which database constraint caused a persistence exception. */
public final class ConstraintViolations {

    private ConstraintViolations() {
    }

    /**
     * Returns {@code true} if {@code ex}, or any of its causes, is a constraint violation of the
     * named constraint (for example {@code uq_users_email}).
     */
    public static boolean isViolationOf(Throwable ex, String constraintName) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof ConstraintViolationException cve
                    && constraintName.equalsIgnoreCase(cve.getConstraintName())) {
                return true;
            }
            if (t.getCause() == t) {
                break;
            }
        }
        return false;
    }
}
