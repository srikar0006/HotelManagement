package com.hotel.guest;

import com.hotel.common.DomainException;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * A guest's email address, trimmed and stored in lower case so "A@X.com" equals "a@x.com".
 */
public record Email(String value) {

    // Simple check: something@something.something, no spaces. Not the full RFC, on purpose.
    private static final Pattern FORMAT = Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)*\\.[A-Za-z]{2,}$");

    public Email {
        if (value == null) {
            throw new DomainException("Email is required");
        }
        value = value.trim().toLowerCase(Locale.ROOT);
        // Invariant: an Email always has the form name@domain.tld
        if (!FORMAT.matcher(value).matches()) {
            throw new DomainException("Invalid email address: '" + value + "'");
        }
    }

    public static Email of(String value) {
        return new Email(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
