package com.hotel.api.dto;

/**
 * Body of POST /api/bookings/{id}/cancel.
 */
public record CancelRequest(String reason) {
}
