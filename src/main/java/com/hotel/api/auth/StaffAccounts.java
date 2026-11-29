package com.hotel.api.auth;

import com.hotel.staff.Staff;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Usernames and passwords of staff. Passwords are kept only as salted SHA-256 hashes.
 * (A real system would use bcrypt/argon2 and a database; this keeps the demo dependency-free.)
 */
public final class StaffAccounts {

    /** What the composition root passes in: a plain password and the staff member it belongs to. */
    public record Account(String password, Staff staff) {
    }

    private record StoredAccount(byte[] passwordHash, Staff staff) {
    }

    private final Map<String, StoredAccount> accounts = new HashMap<>();

    public StaffAccounts(Map<String, Account> plainAccounts) {
        plainAccounts.forEach((username, account) ->
                accounts.put(username, new StoredAccount(hash(username, account.password()), account.staff())));
    }

    /** The staff member if the username and password match, otherwise empty. */
    public Optional<Staff> check(String username, String password) {
        if (username == null || password == null) {
            return Optional.empty();
        }
        StoredAccount account = accounts.get(username);
        if (account == null) {
            return Optional.empty();
        }
        // MessageDigest.isEqual compares in constant time, so timing does not leak how close a guess was.
        boolean matches = MessageDigest.isEqual(account.passwordHash(), hash(username, password));
        return matches ? Optional.of(account.staff()) : Optional.empty();
    }

    private static byte[] hash(String username, String password) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            return sha256.digest(("hotel:" + username + ":" + password).getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available in the JDK", e);
        }
    }
}
