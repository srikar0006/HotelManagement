package com.hotel.api.dto;

import com.hotel.common.DateRange;

import java.time.LocalDate;

/**
 * Body of PATCH /api/bookings/{id}/dates.
 */
public record ModifyDatesRequest(LocalDate checkIn, LocalDate checkOut) {

    public DateRange toStay() {
        return DateRange.of(Fields.require(checkIn, "checkIn"), Fields.require(checkOut, "checkOut"));
    }
}
