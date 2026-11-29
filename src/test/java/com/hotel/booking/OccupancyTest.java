package com.hotel.booking;

import com.hotel.common.DomainException;
import com.hotel.room.RoomType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests Occupancy: at least one adult, valid child ages, capacity and extra-bed rules. */
class OccupancyTest {

    @Test
    void zeroAdultsIsRejected() {
        assertThrows(DomainException.class, () -> new Occupancy(0, List.of(5), false));
    }

    @Test
    void invalidChildAgesAreRejected() {
        assertThrows(DomainException.class, () -> new Occupancy(1, List.of(-1), false));
        assertThrows(DomainException.class, () -> new Occupancy(1, List.of(18), false));
    }

    @Test
    void childrenUnderSixDoNotPay() {
        Occupancy family = new Occupancy(2, List.of(3, 5, 6, 12), false);
        assertEquals(6, family.totalGuests());
        assertEquals(4, family.payingGuests());
    }

    @Test
    void extraGuestsCountedAboveBaseOccupancy() {
        assertEquals(1, Occupancy.adults(3).extraGuestsFor(RoomType.DOUBLE));
        assertEquals(0, new Occupancy(2, List.of(4), false).extraGuestsFor(RoomType.DOUBLE));
    }

    @Test
    void tooManyGuestsDoNotFit() {
        assertFalse(Occupancy.adults(3).fitsIn(RoomType.SINGLE));
        assertThrows(DomainException.class, () -> Occupancy.adults(4).checkFitsIn(RoomType.DOUBLE));
    }

    @Test
    void extraBedAddsOnePlaceButOnlyInDoubleOrSuite() {
        Occupancy fourWithBed = new Occupancy(4, List.of(), true);
        assertTrue(fourWithBed.fitsIn(RoomType.DOUBLE));
        assertFalse(new Occupancy(1, List.of(), true).fitsIn(RoomType.SINGLE));
    }

    @Test
    void bookedRoomRejectsGuestsThatDoNotFit() {
        assertThrows(DomainException.class,
                () -> BookedRoom.of(TestData.room(101, RoomType.SINGLE), Occupancy.adults(3)));
    }
}
