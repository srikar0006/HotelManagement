package com.hotel.api.dto;

/**
 * The JSON body of every error: {"code": "CONFLICT", "message": "Room 301 is already booked ..."}.
 */
public record ErrorResponse(String code, String message) {
}
