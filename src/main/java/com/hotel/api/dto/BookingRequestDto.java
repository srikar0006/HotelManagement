package com.hotel.api.dto;

import com.hotel.billing.PaymentMethod;
import com.hotel.booking.BookingRequest;
import com.hotel.booking.RatePlan;
import com.hotel.guest.GuestId;
import com.hotel.room.Amenity;
import com.hotel.room.RoomType;

import java.time.LocalDate;
import java.util.List;

/**
 * Body of POST /api/quotes and POST /api/bookings. roomType null = any type.
 * depositMethod is only used when booking (default CARD).
 */
public record BookingRequestDto(String guestId, LocalDate checkIn, LocalDate checkOut, RoomType roomType,
                                Integer adults, List<Integer> childAges, Boolean extraBed, List<Amenity> amenities,
                                RatePlan ratePlan, String couponCode, PaymentMethod depositMethod) {

    public BookingRequest toDomain() {
        BookingRequest.Builder builder = BookingRequest.builder()
                .guest(GuestId.of(Fields.require(guestId, "guestId")))
                .dates(Fields.require(checkIn, "checkIn"), Fields.require(checkOut, "checkOut"))
                .roomType(roomType)
                .adults(adults == null ? 1 : adults)
                .extraBed(Boolean.TRUE.equals(extraBed))
                .ratePlan(ratePlan == null ? RatePlan.FLEXIBLE : ratePlan)
                .coupon(couponCode);
        if (childAges != null) {
            builder.children(childAges);
        }
        if (amenities != null) {
            amenities.forEach(builder::amenity);
        }
        return builder.build();
    }

    public PaymentMethod depositMethodOrDefault() {
        return depositMethod == null ? PaymentMethod.CARD : depositMethod;
    }
}
