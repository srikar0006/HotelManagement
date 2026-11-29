package com.hotel.api.dto;

/**
 * Answer to a successful login: the token to send as "Authorization: Bearer ..." and who logged in.
 */
public record LoginResponse(String token, StaffDto staff) {
}
