package com.hotel.room;

import com.hotel.common.DateRange;
import com.hotel.common.DomainException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the Room entity: legal status flow, maintenance blocks, identity and search matching. */
class RoomTest {

    private static final LocalDate JAN_1 = LocalDate.of(2027, 1, 1);

    private Room newRoom() {
        return new Room(RoomId.of("R1"), RoomNumber.of(101), RoomType.DOUBLE, Set.of(Amenity.WIFI));
    }

    @Test
    void roomWithoutRequiredPartsCannotBeCreated() {
        assertThrows(NullPointerException.class,
                () -> new Room(null, RoomNumber.of(101), RoomType.SINGLE, Set.of()));
        assertThrows(NullPointerException.class,
                () -> new Room(RoomId.of("R1"), null, RoomType.SINGLE, Set.of()));
        assertThrows(NullPointerException.class,
                () -> new Room(RoomId.of("R1"), RoomNumber.of(101), null, Set.of()));
    }

    @Test
    void blankRoomIdCannotBeCreated() {
        assertThrows(DomainException.class, () -> RoomId.of(" "));
    }

    @Test
    void newRoomIsAvailable() {
        assertEquals(RoomStatus.AVAILABLE, newRoom().status());
    }

    @Test
    void fullGuestCycle() {
        Room room = newRoom();
        room.occupy();
        room.markDirty();
        room.startCleaning();
        room.finishCleaning();
        assertEquals(RoomStatus.AVAILABLE, room.status());
    }

    @Test
    void dirtyRoomCannotBeOccupied() {
        Room room = newRoom();
        room.occupy();
        room.markDirty();
        DomainException e = assertThrows(DomainException.class, room::occupy);
        assertTrue(e.getMessage().contains("DIRTY"));
        assertFalse(room.isAssignable());
    }

    @Test
    void roomInMaintenanceCannotBeOccupied() {
        Room room = newRoom();
        room.startMaintenance();
        assertThrows(DomainException.class, room::occupy);
        room.endMaintenance();
        assertTrue(room.isAssignable());
    }

    @Test
    void overlappingMaintenanceBlocksAreRejected() {
        Room room = newRoom();
        room.scheduleMaintenance(new MaintenanceBlock(DateRange.of(JAN_1, JAN_1.plusDays(3)), "paint"));
        MaintenanceBlock clash = new MaintenanceBlock(DateRange.of(JAN_1.plusDays(2), JAN_1.plusDays(5)), "plumbing");
        assertThrows(DomainException.class, () -> room.scheduleMaintenance(clash));
    }

    @Test
    void maintenanceBlockNeedsReason() {
        assertThrows(DomainException.class,
                () -> new MaintenanceBlock(DateRange.of(JAN_1, JAN_1.plusDays(1)), ""));
    }

    @Test
    void blockedRoomDoesNotMatchSearch() {
        Room room = newRoom();
        DateRange stay = DateRange.of(JAN_1, JAN_1.plusDays(2));
        assertTrue(RoomSearchCriteria.anyType(stay, 2).matches(room));
        room.scheduleMaintenance(new MaintenanceBlock(stay, "AC repair"));
        assertFalse(RoomSearchCriteria.anyType(stay, 2).matches(room));
    }

    @Test
    void searchChecksTypeCapacityAndAmenities() {
        Room room = newRoom();
        DateRange stay = DateRange.of(JAN_1, JAN_1.plusDays(2));
        assertFalse(RoomSearchCriteria.ofType(stay, 1, RoomType.SUITE).matches(room));
        assertFalse(RoomSearchCriteria.anyType(stay, 4).matches(room));
        assertFalse(new RoomSearchCriteria(stay, 1, null, Set.of(Amenity.SEA_VIEW), false).matches(room));
    }

    @Test
    void searchForZeroGuestsCannotBeCreated() {
        DateRange stay = DateRange.of(JAN_1, JAN_1.plusDays(2));
        assertThrows(DomainException.class, () -> RoomSearchCriteria.anyType(stay, 0));
    }

    @Test
    void amenitiesCannotBeChangedFromOutside() {
        Room room = newRoom();
        assertThrows(UnsupportedOperationException.class, () -> room.amenities().add(Amenity.TV));
    }

    @Test
    void equalityUsesOnlyId() {
        Room a = new Room(RoomId.of("R1"), RoomNumber.of(101), RoomType.SINGLE, Set.of());
        Room b = new Room(RoomId.of("R1"), RoomNumber.of(202), RoomType.SUITE, Set.of());
        Room c = new Room(RoomId.of("R2"), RoomNumber.of(101), RoomType.SINGLE, Set.of());
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
    }
}
