package com.hotel.infrastructure.jdbc;

import com.hotel.notification.DomainEvent;
import com.hotel.notification.EventOutbox;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The outbox table. append() takes the caller's Connection so the event is written in the SAME
 * transaction as the booking change: both are saved, or neither is.
 */
public final class OutboxRepository implements EventOutbox {

    private final JdbcDatabase db;
    private final Clock clock;

    public OutboxRepository(JdbcDatabase db, Clock clock) {
        this.db = Objects.requireNonNull(db);
        this.clock = Objects.requireNonNull(clock);
    }

    /** Adds an event inside the caller's open transaction (does not commit). */
    void append(Connection connection, DomainEvent event) throws SQLException {
        String sql = "INSERT INTO outbox (event_type, payload, created_at) VALUES (?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, event.type());
            statement.setString(2, EventSerializer.toText(event));
            statement.setObject(3, JdbcDatabase.toDb(clock.instant()));
            statement.executeUpdate();
        }
    }

    @Override
    public List<StoredEvent> fetchUnpublished(int limit) {
        String sql = "SELECT id, event_type, payload FROM outbox WHERE published_at IS NULL ORDER BY id LIMIT ?";
        try (Connection connection = db.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, limit);
            List<StoredEvent> events = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    DomainEvent event = EventSerializer.fromText(rows.getString("event_type"), rows.getString("payload"));
                    events.add(new StoredEvent(rows.getLong("id"), event));
                }
            }
            return events;
        } catch (SQLException e) {
            throw JdbcDatabase.failure("Reading the outbox", e);
        }
    }

    @Override
    public void markPublished(long id) {
        String sql = "UPDATE outbox SET published_at = ? WHERE id = ?";
        try (Connection connection = db.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, JdbcDatabase.toDb(clock.instant()));
            statement.setLong(2, id);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw JdbcDatabase.failure("Marking outbox event " + id, e);
        }
    }

    /** How many events are still waiting (for tests and monitoring). */
    public int countUnpublished() {
        try (Connection connection = db.open();
             PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM outbox WHERE published_at IS NULL");
             ResultSet rows = statement.executeQuery()) {
            rows.next();
            return rows.getInt(1);
        } catch (SQLException e) {
            throw JdbcDatabase.failure("Counting the outbox", e);
        }
    }
}
