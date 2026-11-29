package com.hotel.booking.allocation;

import com.hotel.room.RoomSearchCriteria;
import com.hotel.room.RoomType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Runs the shared contract tests against FirstAvailableAllocator, plus its own ordering rule. */
class FirstAvailableAllocatorTest extends RoomAllocatorContractTest {

    @Override
    protected RoomAllocator allocator() {
        return new FirstAvailableAllocator();
    }

    @Test
    void picksLowestRoomNumber() {
        assertEquals(double101, allocator()
                .allocate(RoomSearchCriteria.ofType(stay, 2, RoomType.DOUBLE), allRooms, List.of()).orElseThrow());
    }
}
