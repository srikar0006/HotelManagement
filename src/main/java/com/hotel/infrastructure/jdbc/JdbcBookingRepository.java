package com.hotel.infrastructure.jdbc;

import com.hotel.booking.BookedRoom;
import com.hotel.booking.Booking;
import com.hotel.booking.BookingId;
import com.hotel.booking.BookingRepository;
import com.hotel.booking.BookingStatus;
import com.hotel.booking.Occupancy;
import com.hotel.booking.RatePlan;
import com.hotel.booking.RoomHold;
import com.hotel.common.DateRange;
import com.hotel.common.DomainException;
import com.hotel.common.Money;
import com.hotel.common.TimeWindow;
import com.hotel.guest.GuestId;
import com.hotel.notification.DomainEvent;
import com.hotel.room.RoomId;
import com.hotel.room.RoomNumber;
import com.hotel.room.RoomType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Stores bookings in H2 with OPTIMISTIC LOCKING: an update only succeeds if the row still has the
 * version we loaded ("UPDATE ... WHERE version = ?"). If someone else saved first, 0 rows change
 * and we refuse, instead of silently overwriting their work. The booking's events go into the
 * outbox in the same transaction.
 */
public final class JdbcBookingRepository implements BookingRepository {

    private static final String SELECT = "SELECT * FROM bookings";

    private final JdbcDatabase db;
    private final OutboxRepository outbox;

    public JdbcBookingRepository(JdbcDatabase db, OutboxRepository outbox) {
        this.db = Objects.requireNonNull(db);
        this.outbox = Objects.requireNonNull(outbox);
    }

    @Override
    public void save(Booking booking) {
        List<DomainEvent> events = booking.pullRecordedEvents();
        try (Connection connection = db.open()) {
            connection.setAutoCommit(false);
            try {
                // Outbox rows are written FIRST on purpose: if the booking write then fails
                // (e.g. optimistic-lock conflict), the rollback must also remove these rows.
                for (DomainEvent event : events) {
                    outbox.append(connection, event);
                }
                if (booking.version() == 0) {
                    insert(connection, booking);
                } else {
                    update(connection, booking);
                }
                connection.commit(); // booking row + outbox rows together, or not at all
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw JdbcDatabase.failure("Saving booking " + booking.id(), e);
        }
        booking.markPersisted();
    }

    private void insert(Connection connection, Booking booking) throws SQLException {
        String sql = "INSERT INTO bookings (guest_id, room_id, room_number, room_type, adults, child_ages, extra_bed,"
                + " check_in, check_out, rate_plan, room_charge_paise, tax_paise, status, hold_start, hold_end,"
                + " hold_released, created_at, cancellation_reason, version, id)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            int next = fillColumns(statement, booking);
            statement.setString(next, booking.id().value());
            statement.executeUpdate();
        }
    }

    private void update(Connection connection, Booking booking) throws SQLException {
        String sql = "UPDATE bookings SET guest_id = ?, room_id = ?, room_number = ?, room_type = ?, adults = ?,"
                + " child_ages = ?, extra_bed = ?, check_in = ?, check_out = ?, rate_plan = ?, room_charge_paise = ?,"
                + " tax_paise = ?, status = ?, hold_start = ?, hold_end = ?, hold_released = ?, created_at = ?,"
                + " cancellation_reason = ?, version = version + 1"
                + " WHERE id = ? AND version = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            int next = fillColumns(statement, booking);
            statement.setString(next, booking.id().value());
            statement.setLong(next + 1, booking.version());
            int changed = statement.executeUpdate();
            if (changed == 0) {
                throw new DomainException("Booking " + booking.id()
                        + " was changed by someone else in the meantime; reload it and try again");
            }
        }
    }

    /** Sets the 18 shared columns in order; returns the next free parameter index. */
    private int fillColumns(PreparedStatement statement, Booking booking) throws SQLException {
        BookedRoom room = booking.room();
        statement.setString(1, booking.guestId().value());
        statement.setString(2, room.roomId().value());
        statement.setInt(3, room.roomNumber().value());
        statement.setString(4, room.roomType().name());
        statement.setInt(5, room.occupancy().adults());
        statement.setString(6, room.occupancy().childAges().stream().map(String::valueOf).collect(Collectors.joining(",")));
        statement.setBoolean(7, room.occupancy().extraBed());
        statement.setObject(8, booking.stay().checkIn());
        statement.setObject(9, booking.stay().checkOut());
        statement.setString(10, booking.ratePlan().name());
        statement.setLong(11, booking.roomCharge().paise());
        statement.setLong(12, booking.tax().paise());
        statement.setString(13, booking.status().name());
        statement.setObject(14, JdbcDatabase.toDb(booking.hold().window().start()));
        statement.setObject(15, JdbcDatabase.toDb(booking.hold().window().end()));
        statement.setBoolean(16, booking.hold().isReleased());
        statement.setObject(17, JdbcDatabase.toDb(booking.createdAt()));
        statement.setString(18, booking.cancellationReason().isEmpty() ? null : booking.cancellationReason());
        return 19;
    }

    // ---- queries ---------------------------------------------------------------------------

    @Override
    public Optional<Booking> findById(BookingId id) {
        List<Booking> found = query(SELECT + " WHERE id = ?", id.value());
        return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0));
    }

    @Override
    public List<Booking> findAll() {
        return query(SELECT + " ORDER BY created_at, id");
    }

    @Override
    public List<Booking> findByGuest(GuestId guestId) {
        return query(SELECT + " WHERE guest_id = ? ORDER BY created_at, id", guestId.value());
    }

    @Override
    public List<Booking> findByStatus(BookingStatus status) {
        return query(SELECT + " WHERE status = ? ORDER BY created_at, id", status.name());
    }

    /** Done in SQL instead of loading every booking: overlap means checkIn < other.checkOut AND other.checkIn < checkOut. */
    @Override
    public List<Booking> findActiveOverlapping(DateRange stay) {
        return query(SELECT + " WHERE status IN ('PENDING', 'CONFIRMED', 'CHECKED_IN')"
                + " AND check_in < ? AND check_out > ? ORDER BY created_at, id", stay.checkOut(), stay.checkIn());
    }

    private List<Booking> query(String sql, Object... parameters) {
        try (Connection connection = db.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < parameters.length; i++) {
                statement.setObject(i + 1, parameters[i]);
            }
            List<Booking> bookings = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    bookings.add(toBooking(rows));
                }
            }
            return bookings;
        } catch (SQLException e) {
            throw JdbcDatabase.failure("Loading bookings", e);
        }
    }

    /** Rebuilds a Booking through Booking.restore(), so its invariants are checked again on load. */
    private Booking toBooking(ResultSet row) throws SQLException {
        Occupancy occupancy = new Occupancy(row.getInt("adults"), parseAges(row.getString("child_ages")),
                row.getBoolean("extra_bed"));
        BookedRoom room = new BookedRoom(RoomId.of(row.getString("room_id")), RoomNumber.of(row.getInt("room_number")),
                RoomType.valueOf(row.getString("room_type")), occupancy);
        DateRange stay = DateRange.of(row.getObject("check_in", LocalDate.class), row.getObject("check_out", LocalDate.class));
        RoomHold hold = new RoomHold(new TimeWindow(
                JdbcDatabase.fromDb(row.getObject("hold_start", OffsetDateTime.class)),
                JdbcDatabase.fromDb(row.getObject("hold_end", OffsetDateTime.class))), row.getBoolean("hold_released"));
        return Booking.restore(BookingId.of(row.getString("id")), GuestId.of(row.getString("guest_id")), room, stay,
                RatePlan.valueOf(row.getString("rate_plan")), Money.ofPaise(row.getLong("room_charge_paise")),
                Money.ofPaise(row.getLong("tax_paise")), BookingStatus.valueOf(row.getString("status")), hold,
                JdbcDatabase.fromDb(row.getObject("created_at", OffsetDateTime.class)),
                row.getString("cancellation_reason"), row.getLong("version"));
    }

    private static List<Integer> parseAges(String text) {
        List<Integer> ages = new ArrayList<>();
        for (String age : text.split(",")) {
            if (!age.isBlank()) {
                ages.add(Integer.parseInt(age.trim()));
            }
        }
        return ages;
    }
}
