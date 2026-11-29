package com.hotel.api.dto;

/**
 * Small helper for request DTOs: a missing JSON field is a bad request (HTTP 400).
 */
final class Fields {

    private Fields() {
    }

    static <T> T require(T value, String name) {
        if (value == null) {
            throw new IllegalArgumentException("Field '" + name + "' is required");
        }
        return value;
    }
}
