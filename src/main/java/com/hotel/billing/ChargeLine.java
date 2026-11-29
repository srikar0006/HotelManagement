package com.hotel.billing;

import com.hotel.common.DomainException;
import com.hotel.common.Money;

import java.time.LocalDate;

/**
 * One line on a guest's bill, e.g. "Room 301, 2 nights - ₹15,300.00" or "Laundry - ₹400.00".
 */
public record ChargeLine(LocalDate date, String description, Type type, Money amount) {

    /** What the line is for. */
    public enum Type { ROOM, TAX, SERVICE }

    public ChargeLine {
        if (date == null || type == null || amount == null) {
            throw new DomainException("A charge line needs a date, type and amount");
        }
        // Invariant: every charge line has a description and a positive amount
        if (description == null || description.isBlank()) {
            throw new DomainException("A charge line needs a description");
        }
        if (amount.isZero()) {
            throw new DomainException("A charge line must be more than ₹0");
        }
    }

    @Override
    public String toString() {
        return date + "  " + description + "  " + amount;
    }
}
