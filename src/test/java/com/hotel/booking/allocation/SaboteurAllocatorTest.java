package com.hotel.booking.allocation;

import org.junit.jupiter.api.Disabled;

/**
 * Runs the contract tests against the deliberately broken SaboteurAllocator.
 *
 * It is @Disabled because it is SUPPOSED to fail: remove @Disabled and run it, and you will see
 * neverReturnsARoomWithAnOverlappingBooking and returnsEmptyWhenEverySuitableRoomIsTaken go red.
 * That is the proof that the contract suite really catches an allocator that double-books a room.
 */
@Disabled("Proof that the contract tests catch bugs: this allocator double-books, so these tests must fail")
class SaboteurAllocatorTest extends RoomAllocatorContractTest {

    @Override
    protected RoomAllocator allocator() {
        return new SaboteurAllocator();
    }
}
