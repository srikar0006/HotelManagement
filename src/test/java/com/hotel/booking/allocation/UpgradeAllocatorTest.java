package com.hotel.booking.allocation;

import com.hotel.booking.TestData;
import com.hotel.room.Room;
import com.hotel.room.RoomSearchCriteria;
import com.hotel.room.RoomType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Runs the shared contract tests against UpgradeAllocator, plus its upgrade rule. */
class UpgradeAllocatorTest extends RoomAllocatorContractTest {

    @Override
    protected RoomAllocator allocator() {
        return new UpgradeAllocator(new FirstAvailableAllocator());
    }

    @Test
    void givesRequestedTypeWhenFree() {
        Room room = allocator().allocate(RoomSearchCriteria.ofType(stay, 1, RoomType.SINGLE), allRooms, List.of())
                .orElseThrow();
        assertEquals(single201, room);
    }

    @Test
    void upgradesWhenRequestedTypeIsSoldOut() {
        var singleTaken = List.of(TestData.confirmedBooking(single201, stay));
        Room room = allocator().allocate(RoomSearchCriteria.ofType(stay, 1, RoomType.SINGLE), allRooms, singleTaken)
                .orElseThrow();
        assertEquals(RoomType.DOUBLE, room.type());
    }
}
