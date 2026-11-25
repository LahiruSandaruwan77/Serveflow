package lk.serveflow.identity.api;

import java.util.UUID;

/**
 * The user making the current request, taken from the validated access token. Other modules use
 * this instead of reading JWTs themselves.
 *
 * <p>Only the user id is known from the token (ADR-03). Status, roles and memberships must be read
 * from the database on each request.
 */
public interface CurrentUser {

    /**
     * The authenticated user's id.
     *
     * @throws IllegalStateException if the request is not authenticated with an access token; only
     *     call this from endpoints that require authentication
     */
    UUID id();
}
