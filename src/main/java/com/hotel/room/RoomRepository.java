package com.hotel.room;

import java.util.List;
import java.util.Optional;

/**
 * Port for storing and finding rooms. The domain depends on this interface only;
 * in-memory and JDBC versions live in com.hotel.infrastructure.
 */
public interface RoomRepository {

    /**
     * Saves a new room or updates an existing one.
     * Contract: throws DomainException if a DIFFERENT room already uses the same RoomNumber
     * (Invariant: room numbers are unique in the hotel).
     */
    void save(Room room);

    Optional<Room> findById(RoomId id);

    Optional<Room> findByNumber(RoomNumber number);

    List<Room> findByType(RoomType type);

    List<Room> findAll();
}
