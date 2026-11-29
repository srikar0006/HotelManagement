package com.hotel.api.auth;

/**
 * No valid login token was sent (HTTP 401).
 */
public class UnauthorizedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public UnauthorizedException(String message) {
        super(message);
    }
}
