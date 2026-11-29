package com.hotel.api.dto;

import com.hotel.room.Room;

import java.util.List;

/**
 * A room as shown on the room board.
 */
public record RoomDto(String id, int number, int floor, String type, String status, List<String> amenities,
                      int baseOccupancy, int maxOccupancy, boolean extraBedAllowed) {

    public static RoomDto from(Room room) {
        List<String> amenities = room.amenities().stream().map(Enum::name).sorted().toList();
        return new RoomDto(room.id().value(), room.number().value(), room.floor(), room.type().name(),
                room.status().name(), amenities, room.type().baseOccupancy(), room.type().maxOccupancy(),
                room.type().extraBedAllowed());
    }
}
