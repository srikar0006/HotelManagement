package com.hotel.booking.allocation;

import com.hotel.booking.Booking;
import com.hotel.common.DomainException;
import com.hotel.common.Money;
import com.hotel.room.Room;
import com.hotel.room.RoomSearchCriteria;
import com.hotel.room.RoomType;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Picks the free, suitable room with the lowest nightly base rate (ties: lowest room number).
 * Useful for "any type" searches. Rates are injected so this class knows nothing about pricing rules.
 */
public final class CheapestRoomAllocator implements RoomAllocator {

    private final Map<RoomType, Money> nightlyRates;

    public CheapestRoomAllocator(Map<RoomType, Money> nightlyRates) {
        // Invariant: there is a rate for every room type
        for (RoomType type : RoomType.values()) {
            if (!nightlyRates.containsKey(type)) {
                throw new DomainException("Missing nightly rate for " + type);
            }
        }
        this.nightlyRates = new EnumMap<>(nightlyRates);
    }

    @Override
    public Optional<Room> allocate(RoomSearchCriteria criteria, List<Room> rooms, List<Booking> activeBookings) {
        Comparator<Room> byPrice = Comparator.comparing(room -> nightlyRates.get(room.type()));
        Comparator<Room> byPriceThenNumber = byPrice.thenComparingInt(room -> room.number().value());
        return rooms.stream()
                .filter(room -> RoomAllocator.isSuitableAndFree(room, criteria, activeBookings))
                .min(byPriceThenNumber);
    }
}
