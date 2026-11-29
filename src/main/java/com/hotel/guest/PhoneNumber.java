package com.hotel.guest;

import com.hotel.common.DomainException;

/**
 * An Indian mobile number, always stored as "+91" followed by 10 digits.
 * Accepts input like "9876543210", "+91 98765 43210" or "091-9876543210".
 */
public record PhoneNumber(String value) {

    public PhoneNumber {
        if (value == null) {
            throw new DomainException("Phone number is required");
        }
        value = normalise(value);
        // Invariant: a phone number is +91 then 10 digits, the first being 6, 7, 8 or 9
        if (!value.matches("\\+91[6-9]\\d{9}")) {
            throw new DomainException("Invalid Indian mobile number: '" + value + "'");
        }
    }

    public static PhoneNumber of(String value) {
        return new PhoneNumber(value);
    }

    /** Removes spaces and dashes and turns any 0/91/+91 prefix into "+91". */
    private static String normalise(String raw) {
        String digits = raw.replaceAll("[\\s-]", "");
        if (digits.startsWith("+91")) {
            return digits;
        }
        if (digits.startsWith("091") && digits.length() == 13) {
            return "+91" + digits.substring(3);
        }
        if (digits.startsWith("91") && digits.length() == 12) {
            return "+91" + digits.substring(2);
        }
        if (digits.startsWith("0") && digits.length() == 11) {
            return "+91" + digits.substring(1);
        }
        return "+91" + digits;
    }

    @Override
    public String toString() {
        return value;
    }
}
