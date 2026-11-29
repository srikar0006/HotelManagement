package com.hotel.booking;

import com.hotel.common.DateRange;
import com.hotel.common.DomainException;
import com.hotel.guest.GuestId;
import com.hotel.room.Amenity;
import com.hotel.room.RoomSearchCriteria;
import com.hotel.room.RoomType;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Everything a guest asks for when booking. Build it with BookingRequest.builder().
 * roomType null means "any type"; couponCode empty means "no coupon".
 */
public record BookingRequest(GuestId guestId, DateRange stay, RoomType roomType, Occupancy occupancy,
                             Set<Amenity> amenities, RatePlan ratePlan, String couponCode) {

    public BookingRequest {
        // Invariant: a request always says who, when, how many and on which rate plan
        if (guestId == null || stay == null || occupancy == null || ratePlan == null) {
            throw new DomainException("A booking request needs a guest, dates, occupancy and rate plan");
        }
        amenities = (amenities == null) ? Set.of() : Set.copyOf(amenities);
        couponCode = (couponCode == null) ? "" : couponCode.trim().toUpperCase();
    }

    public boolean hasCoupon() {
        return !couponCode.isEmpty();
    }

    /** Turns this request into a room search for the allocator. */
    public RoomSearchCriteria toSearchCriteria() {
        return new RoomSearchCriteria(stay, occupancy.totalGuests(), roomType, amenities, occupancy.extraBed());
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Step-by-step builder, because the request has many optional parts. */
    public static final class Builder {
        private GuestId guestId;
        private LocalDate checkIn;
        private LocalDate checkOut;
        private RoomType roomType;
        private int adults = 1;
        private final List<Integer> childAges = new ArrayList<>();
        private boolean extraBed;
        private final Set<Amenity> amenities = EnumSet.noneOf(Amenity.class);
        private RatePlan ratePlan = RatePlan.FLEXIBLE;
        private String couponCode = "";

        private Builder() {
        }

        public Builder guest(GuestId guestId) {
            this.guestId = guestId;
            return this;
        }

        public Builder dates(LocalDate checkIn, LocalDate checkOut) {
            this.checkIn = checkIn;
            this.checkOut = checkOut;
            return this;
        }

        public Builder stay(DateRange stay) {
            return dates(stay.checkIn(), stay.checkOut());
        }

        public Builder roomType(RoomType roomType) {
            this.roomType = roomType;
            return this;
        }

        public Builder adults(int adults) {
            this.adults = adults;
            return this;
        }

        public Builder child(int age) {
            this.childAges.add(age);
            return this;
        }

        public Builder children(List<Integer> ages) {
            this.childAges.addAll(ages);
            return this;
        }

        public Builder extraBed(boolean extraBed) {
            this.extraBed = extraBed;
            return this;
        }

        public Builder amenity(Amenity amenity) {
            this.amenities.add(amenity);
            return this;
        }

        public Builder ratePlan(RatePlan ratePlan) {
            this.ratePlan = ratePlan;
            return this;
        }

        public Builder coupon(String couponCode) {
            this.couponCode = couponCode;
            return this;
        }

        /** Validates everything (via the records' constructors) and creates the request. */
        public BookingRequest build() {
            if (checkIn == null || checkOut == null) {
                throw new DomainException("Check-in and check-out dates are required");
            }
            DateRange stay = DateRange.of(checkIn, checkOut);
            Occupancy occupancy = new Occupancy(adults, childAges, extraBed);
            return new BookingRequest(guestId, stay, roomType, occupancy, amenities, ratePlan, couponCode);
        }
    }
}
