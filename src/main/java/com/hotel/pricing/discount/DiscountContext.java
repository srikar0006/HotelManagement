package com.hotel.pricing.discount;

import com.hotel.common.DateRange;
import com.hotel.common.DomainException;
import com.hotel.guest.LoyaltyTier;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/**
 * The facts a discount rule may look at: the stay, when the booking is made, the guest's tier
 * and how full the hotel is on the first night.
 */
public record DiscountContext(DateRange stay, Instant bookedAt, ZoneId hotelZone, LoyaltyTier tier,
                              int hotelOccupancyPercent) {

    public DiscountContext {
        if (stay == null || bookedAt == null || hotelZone == null || tier == null) {
            throw new DomainException("A discount context needs a stay, booking time, zone and tier");
        }
        // Invariant: occupancy is a percentage 0-100
        if (hotelOccupancyPercent < 0 || hotelOccupancyPercent > 100) {
            throw new DomainException("Occupancy must be 0-100%, got " + hotelOccupancyPercent);
        }
    }

    /** Whole calendar days from the booking day to the check-in day. */
    public long daysBeforeCheckIn() {
        LocalDate bookingDay = LocalDate.ofInstant(bookedAt, hotelZone);
        return ChronoUnit.DAYS.between(bookingDay, stay.checkIn());
    }

    /** Exact time left until check-in (14:00 on the check-in date). */
    public Duration timeUntilCheckIn() {
        return Duration.between(bookedAt, stay.checkInMoment(hotelZone));
    }
}
