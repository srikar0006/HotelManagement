package com.hotel.common;

/**
 * Thrown when a business rule (invariant or state transition) would be broken.
 * Unchecked, because a broken rule is a programming or input error the caller must fix.
 */
public class DomainException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DomainException(String message) {
        super(message);
    }
}
