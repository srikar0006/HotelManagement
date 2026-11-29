package com.hotel.infrastructure.memory;

import com.hotel.common.DomainException;
import com.hotel.room.Room;
import com.hotel.room.RoomId;
import com.hotel.room.RoomNumber;
import com.hotel.room.RoomRepository;
import com.hotel.room.RoomType;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps rooms in a thread-safe map. Data is lost when the program stops.
 */
public final class InMemoryRoomRepository implements RoomRepository {

    private final Map<RoomId, Room> rooms = new ConcurrentHashMap<>();

    @Override
    public synchronized void save(Room room) {
        // Invariant: room numbers are unique (synchronized so two threads cannot both pass this check)
        Optional<Room> sameNumber = findByNumber(room.number());
        if (sameNumber.isPresent() && !sameNumber.get().equals(room)) {
            throw new DomainException("Room number " + room.number() + " is already used");
        }
        rooms.put(room.id(), room);
    }

    @Override
    public Optional<Room> findById(RoomId id) {
        return Optional.ofNullable(rooms.get(id));
    }

    @Override
    public Optional<Room> findByNumber(RoomNumber number) {
        return rooms.values().stream().filter(room -> room.number().equals(number)).findFirst();
    }

    @Override
    public List<Room> findByType(RoomType type) {
        return findAll().stream().filter(room -> room.type() == type).toList();
    }

    @Override
    public List<Room> findAll() {
        return rooms.values().stream()
                .sorted(Comparator.comparingInt(room -> room.number().value()))
                .toList();
    }
}
