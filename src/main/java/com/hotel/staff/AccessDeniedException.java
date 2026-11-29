package com.hotel.staff;

import com.hotel.common.DomainException;

/**
 * Thrown when a staff member tries something their role does not allow.
 */
public class AccessDeniedException extends DomainException {

    private static final long serialVersionUID = 1L;

    public AccessDeniedException(String message) {
        super(message);
    }
}
