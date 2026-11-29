package com.hotel.booking;

import com.hotel.common.DomainException;
import com.hotel.room.Room;
import com.hotel.room.RoomId;
import com.hotel.room.RoomNumber;
import com.hotel.room.RoomType;

/**
 * The room a booking uses and who sleeps in it. A snapshot, so the booking still reads well later.
 */
public record BookedRoom(RoomId roomId, RoomNumber roomNumber, RoomType roomType, Occupancy occupancy) {

    public BookedRoom {
        if (roomId == null || roomNumber == null || roomType == null || occupancy == null) {
            throw new DomainException("A booked room needs a room id, number, type and occupancy");
        }
        // Invariant: the guests always fit in the booked room's type
        occupancy.checkFitsIn(roomType);
    }

    public static BookedRoom of(Room room, Occupancy occupancy) {
        return new BookedRoom(room.id(), room.number(), room.type(), occupancy);
    }
}
