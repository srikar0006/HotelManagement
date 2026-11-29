package com.hotel.guest;

import com.hotel.common.DomainException;

import java.util.Locale;

/**
 * A government ID shown at check-in, e.g. an Aadhaar card or passport.
 * toString() hides most of the number so it never leaks into logs.
 */
public record IdProof(Type type, String number) {

    /** The accepted kinds of ID, each with the format its number must have. */
    public enum Type {
        AADHAAR("\\d{12}"),
        PASSPORT("[A-Z]\\d{7}"),
        DRIVING_LICENCE("[A-Z]{2}\\d{13}"),
        VOTER_ID("[A-Z]{3}\\d{7}");

        private final String pattern;

        Type(String pattern) {
            this.pattern = pattern;
        }

        boolean isValid(String number) {
            return number.matches(pattern);
        }
    }

    public IdProof {
        if (type == null || number == null) {
            throw new DomainException("ID proof needs a type and a number");
        }
        number = number.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
        // Invariant: the number always matches the format of its ID type
        if (!type.isValid(number)) {
            throw new DomainException("Invalid " + type + " number");
        }
    }

    public static IdProof of(Type type, String number) {
        return new IdProof(type, number);
    }

    /** Shows only the last 4 characters, e.g. "AADHAAR ********1234". */
    @Override
    public String toString() {
        String lastFour = number.substring(number.length() - 4);
        return type + " " + "*".repeat(number.length() - 4) + lastFour;
    }
}
