package com.hotel.booking.allocation;

import com.hotel.common.DomainException;
import com.hotel.common.Money;
import com.hotel.room.RoomSearchCriteria;
import com.hotel.room.RoomType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Runs the shared contract tests against CheapestRoomAllocator, plus its own price rule. */
class CheapestRoomAllocatorTest extends RoomAllocatorContractTest {

    private static final Map<RoomType, Money> RATES = Map.of(
            RoomType.SINGLE, Money.rupees(2500),
            RoomType.DOUBLE, Money.rupees(4000),
            RoomType.SUITE, Money.rupees(9000));

    @Override
    protected RoomAllocator allocator() {
        return new CheapestRoomAllocator(RATES);
    }

    @Test
    void picksCheapestTypeForAnyTypeSearch() {
        // Room 101 (DOUBLE) has the lowest number, but 201 (SINGLE) is cheaper.
        assertEquals(single201, allocator()
                .allocate(RoomSearchCriteria.anyType(stay, 1), allRooms, List.of()).orElseThrow());
    }

    @Test
    void missingRateIsRejected() {
        assertThrows(DomainException.class, () -> new CheapestRoomAllocator(Map.of(RoomType.SINGLE, Money.rupees(1))));
    }
}
