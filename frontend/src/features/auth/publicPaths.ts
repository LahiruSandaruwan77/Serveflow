/**
 * Staff-side pages that an anonymous visitor may open: login, registration, and the pages behind a
 * shared link (invitations, FR-074; password reset, FR-075). An ended session never sends the
 * visitor from these to `/login?next=…`.
 */
const PUBLIC_PATH = /^\/(?:login|register|invitations\/[^/]+|reset-password\/[^/]+)(?:\/|$)/;

/** `pathname` is the path alone, without the query string or hash. */
export function isPublicAuthPath(pathname: string): boolean {
  return PUBLIC_PATH.test(pathname);
}
