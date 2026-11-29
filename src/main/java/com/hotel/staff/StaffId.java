package com.hotel.staff;

import com.hotel.common.DomainException;

/**
 * The unique identity of a staff member, e.g. "S-01".
 */
public record StaffId(String value) {

    public StaffId {
        // Invariant: a staff ID is never null or blank
        if (value == null || value.isBlank()) {
            throw new DomainException("Staff ID cannot be blank");
        }
    }

    public static StaffId of(String value) {
        return new StaffId(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
