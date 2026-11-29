package com.hotel.room;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static com.hotel.room.RoomStatus.AVAILABLE;
import static com.hotel.room.RoomStatus.CLEANING;
import static com.hotel.room.RoomStatus.DIRTY;
import static com.hotel.room.RoomStatus.MAINTENANCE;
import static com.hotel.room.RoomStatus.OCCUPIED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests every arrow (and some missing arrows) of the RoomStatus state machine. */
class RoomStatusTest {

    @Test
    void allowedTransitionsMatchTheDiagram() {
        assertEquals(Set.of(OCCUPIED, MAINTENANCE), AVAILABLE.allowedNext());
        assertEquals(Set.of(AVAILABLE, DIRTY), OCCUPIED.allowedNext());
        assertEquals(Set.of(CLEANING), DIRTY.allowedNext());
        assertEquals(Set.of(AVAILABLE), CLEANING.allowedNext());
        assertEquals(Set.of(AVAILABLE), MAINTENANCE.allowedNext());
    }

    @Test
    void dirtyRoomCannotSkipCleaning() {
        assertFalse(DIRTY.canMoveTo(AVAILABLE));
        assertFalse(DIRTY.canMoveTo(OCCUPIED));
    }

    @Test
    void occupiedRoomCannotGoToMaintenance() {
        assertFalse(OCCUPIED.canMoveTo(MAINTENANCE));
    }

    @Test
    void noStateMovesToItself() {
        for (RoomStatus status : RoomStatus.values()) {
            assertFalse(status.canMoveTo(status), status + " should not move to itself");
        }
    }

    @Test
    void onlyAvailableRoomsAreAssignable() {
        assertTrue(AVAILABLE.isAssignable());
        assertFalse(OCCUPIED.isAssignable());
        assertFalse(DIRTY.isAssignable());
        assertFalse(CLEANING.isAssignable());
        assertFalse(MAINTENANCE.isAssignable());
    }
}
