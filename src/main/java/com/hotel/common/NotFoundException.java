package com.hotel.common;

/**
 * Thrown when something looked up by its ID does not exist, e.g. an unknown booking ID.
 * It is a DomainException, so callers that do not care about the difference can catch that.
 */
public class NotFoundException extends DomainException {

    private static final long serialVersionUID = 1L;

    public NotFoundException(String message) {
        super(message);
    }
}
