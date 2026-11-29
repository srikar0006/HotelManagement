package com.hotel.infrastructure.jdbc;

import com.hotel.common.DateRange;
import com.hotel.common.DomainException;
import com.hotel.room.Amenity;
import com.hotel.room.MaintenanceBlock;
import com.hotel.room.Room;
import com.hotel.room.RoomId;
import com.hotel.room.RoomNumber;
import com.hotel.room.RoomRepository;
import com.hotel.room.RoomStatus;
import com.hotel.room.RoomType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Stores rooms (and their maintenance blocks) in H2. The UNIQUE constraint on room_number
 * enforces the "room numbers are unique" invariant even across several programs.
 */
public final class JdbcRoomRepository implements RoomRepository {

    private static final String SELECT = "SELECT id, room_number, room_type, status, amenities FROM rooms";

    private final JdbcDatabase db;

    public JdbcRoomRepository(JdbcDatabase db) {
        this.db = Objects.requireNonNull(db);
    }

    @Override
    public void save(Room room) {
        try (Connection connection = db.open()) {
            connection.setAutoCommit(false);
            try {
                upsertRoom(connection, room);
                replaceBlocks(connection, room);
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                if (JdbcDatabase.isDuplicate(e)) {
                    throw new DomainException("Room number " + room.number() + " is already used");
                }
                throw e;
            }
        } catch (SQLException e) {
            throw JdbcDatabase.failure("Saving room " + room.number(), e);
        }
    }

    private void upsertRoom(Connection connection, Room room) throws SQLException {
        String sql = "MERGE INTO rooms (id, room_number, room_type, status, amenities) KEY (id) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, room.id().value());
            statement.setInt(2, room.number().value());
            statement.setString(3, room.type().name());
            statement.setString(4, room.status().name());
            statement.setString(5, room.amenities().stream().map(Enum::name).sorted().collect(Collectors.joining(",")));
            statement.executeUpdate();
        }
    }

    private void replaceBlocks(Connection connection, Room room) throws SQLException {
        try (PreparedStatement delete = connection.prepareStatement("DELETE FROM maintenance_blocks WHERE room_id = ?")) {
            delete.setString(1, room.id().value());
            delete.executeUpdate();
        }
        String sql = "INSERT INTO maintenance_blocks (room_id, start_date, end_date, reason) VALUES (?, ?, ?, ?)";
        try (PreparedStatement insert = connection.prepareStatement(sql)) {
            for (MaintenanceBlock block : room.maintenanceBlocks()) {
                insert.setString(1, room.id().value());
                insert.setObject(2, block.period().checkIn());
                insert.setObject(3, block.period().checkOut());
                insert.setString(4, block.reason());
                insert.executeUpdate();
            }
        }
    }

    @Override
    public Optional<Room> findById(RoomId id) {
        return queryOne(SELECT + " WHERE id = ?", id.value());
    }

    @Override
    public Optional<Room> findByNumber(RoomNumber number) {
        return queryOne(SELECT + " WHERE room_number = ?", number.value());
    }

    @Override
    public List<Room> findByType(RoomType type) {
        return queryMany(SELECT + " WHERE room_type = ? ORDER BY room_number", type.name());
    }

    @Override
    public List<Room> findAll() {
        return queryMany(SELECT + " ORDER BY room_number");
    }

    private Optional<Room> queryOne(String sql, Object parameter) {
        List<Room> rooms = queryMany(sql, parameter);
        return rooms.isEmpty() ? Optional.empty() : Optional.of(rooms.get(0));
    }

    private List<Room> queryMany(String sql, Object... parameters) {
        try (Connection connection = db.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < parameters.length; i++) {
                statement.setObject(i + 1, parameters[i]);
            }
            List<Room> rooms = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    rooms.add(toRoom(connection, rows));
                }
            }
            return rooms;
        } catch (SQLException e) {
            throw JdbcDatabase.failure("Loading rooms", e);
        }
    }

    private Room toRoom(Connection connection, ResultSet row) throws SQLException {
        Room room = new Room(RoomId.of(row.getString("id")), RoomNumber.of(row.getInt("room_number")),
                RoomType.valueOf(row.getString("room_type")), parseAmenities(row.getString("amenities")),
                RoomStatus.valueOf(row.getString("status")));
        for (MaintenanceBlock block : loadBlocks(connection, room.id())) {
            room.scheduleMaintenance(block);
        }
        return room;
    }

    private List<MaintenanceBlock> loadBlocks(Connection connection, RoomId roomId) throws SQLException {
        String sql = "SELECT start_date, end_date, reason FROM maintenance_blocks WHERE room_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, roomId.value());
            List<MaintenanceBlock> blocks = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    DateRange period = DateRange.of(rows.getObject("start_date", java.time.LocalDate.class),
                            rows.getObject("end_date", java.time.LocalDate.class));
                    blocks.add(new MaintenanceBlock(period, rows.getString("reason")));
                }
            }
            return blocks;
        }
    }

    private static Set<Amenity> parseAmenities(String text) {
        Set<Amenity> amenities = EnumSet.noneOf(Amenity.class);
        for (String name : text.split(",")) {
            if (!name.isBlank()) {
                amenities.add(Amenity.valueOf(name.trim()));
            }
        }
        return amenities;
    }
}
