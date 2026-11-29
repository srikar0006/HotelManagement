package com.hotel.api.auth;

import com.hotel.staff.Staff;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simple token login: a successful login gets a random token valid for 12 hours, which the client
 * sends as "Authorization: Bearer &lt;token&gt;". Tokens live in memory, so a restart logs everyone out.
 */
@Component
public class TokenService {

    public static final Duration VALIDITY = Duration.ofHours(12);

    private record Session(Staff staff, Instant expiresAt) {
    }

    private final StaffAccounts accounts;
    private final Clock clock;
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    public TokenService(StaffAccounts accounts, Clock clock) {
        this.accounts = accounts;
        this.clock = clock;
    }

    public String login(String username, String password) {
        Staff staff = accounts.check(username, password)
                .orElseThrow(() -> new UnauthorizedException("Wrong username or password"));
        if (!staff.isActive()) {
            throw new UnauthorizedException(staff.name() + " no longer works here");
        }
        String token = UUID.randomUUID().toString();
        sessions.put(token, new Session(staff, clock.instant().plus(VALIDITY)));
        return token;
    }

    /** The logged-in staff member for this token, if it exists and has not expired. */
    public Optional<Staff> staffFor(String token) {
        Session session = token == null ? null : sessions.get(token);
        if (session == null) {
            return Optional.empty();
        }
        if (!clock.instant().isBefore(session.expiresAt())) {
            sessions.remove(token);
            return Optional.empty();
        }
        return Optional.of(session.staff());
    }

    public void logout(String token) {
        sessions.remove(token);
    }
}
