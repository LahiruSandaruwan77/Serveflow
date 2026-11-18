package lk.serveflow.shared.web;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.regex.Pattern;

import jakarta.servlet.http.HttpServletRequest;

/**
 * The client's IP address for audit entries. Uses {@link HttpServletRequest#getRemoteAddr()} only;
 * {@code X-Forwarded-For} is honoured only once the deployment configures
 * {@code server.forward-headers-strategy} for a trusted proxy.
 */
public final class ClientIp {

    // IPv4 / IPv6 literal characters only, so InetAddress.getByName never does a DNS lookup.
    private static final Pattern IP_LITERAL = Pattern.compile("^[0-9A-Fa-f:.]+$");

    private ClientIp() {
    }

    /** Returns the remote address, or {@code null} if it is missing or not an IP literal. */
    public static InetAddress of(HttpServletRequest request) {
        String remote = request.getRemoteAddr();
        if (remote == null || !IP_LITERAL.matcher(remote).matches()) {
            return null;
        }
        try {
            return InetAddress.getByName(remote);
        } catch (UnknownHostException ex) {
            return null;
        }
    }
}
