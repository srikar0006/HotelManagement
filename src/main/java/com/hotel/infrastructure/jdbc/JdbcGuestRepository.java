package com.hotel.infrastructure.jdbc;

import com.hotel.common.DomainException;
import com.hotel.guest.Email;
import com.hotel.guest.Guest;
import com.hotel.guest.GuestId;
import com.hotel.guest.GuestRepository;
import com.hotel.guest.IdProof;
import com.hotel.guest.LoyaltyTier;
import com.hotel.guest.PhoneNumber;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Stores guests in H2. Loading goes through the Guest constructor, so a row that breaks an
 * invariant (e.g. an under-age guest) can never come back as a Guest object.
 */
public final class JdbcGuestRepository implements GuestRepository {

    private static final String SELECT = "SELECT * FROM guests";

    private final JdbcDatabase db;

    public JdbcGuestRepository(JdbcDatabase db) {
        this.db = Objects.requireNonNull(db);
    }

    @Override
    public void save(Guest guest) {
        String sql = "MERGE INTO guests (id, name, email, phone, date_of_birth, id_proof_type, id_proof_number,"
                + " registered_on, tier, blacklisted, blacklist_reason) KEY (id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection connection = db.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, guest.id().value());
            statement.setString(2, guest.name());
            statement.setString(3, guest.email().value());
            statement.setString(4, guest.phone().value());
            statement.setObject(5, guest.dateOfBirth());
            statement.setString(6, guest.idProof().type().name());
            statement.setString(7, guest.idProof().number());
            statement.setObject(8, guest.registeredOn());
            statement.setString(9, guest.tier().name());
            statement.setBoolean(10, guest.isBlacklisted());
            statement.setString(11, guest.isBlacklisted() ? guest.blacklistReason() : null);
            statement.executeUpdate();
        } catch (SQLException e) {
            if (JdbcDatabase.isDuplicate(e)) {
                throw new DomainException("Email " + guest.email() + " is already registered");
            }
            throw JdbcDatabase.failure("Saving guest " + guest.id(), e);
        }
    }

    @Override
    public Optional<Guest> findById(GuestId id) {
        List<Guest> found = query(SELECT + " WHERE id = ?", id.value());
        return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0));
    }

    @Override
    public Optional<Guest> findByEmail(Email email) {
        List<Guest> found = query(SELECT + " WHERE email = ?", email.value());
        return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0));
    }

    @Override
    public List<Guest> findAll() {
        return query(SELECT + " ORDER BY name");
    }

    private List<Guest> query(String sql, Object... parameters) {
        try (Connection connection = db.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < parameters.length; i++) {
                statement.setObject(i + 1, parameters[i]);
            }
            List<Guest> guests = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    guests.add(toGuest(rows));
                }
            }
            return guests;
        } catch (SQLException e) {
            throw JdbcDatabase.failure("Loading guests", e);
        }
    }

    private Guest toGuest(ResultSet row) throws SQLException {
        Guest guest = new Guest(GuestId.of(row.getString("id")), row.getString("name"),
                Email.of(row.getString("email")), PhoneNumber.of(row.getString("phone")),
                row.getObject("date_of_birth", LocalDate.class),
                IdProof.of(IdProof.Type.valueOf(row.getString("id_proof_type")), row.getString("id_proof_number")),
                row.getObject("registered_on", LocalDate.class), LoyaltyTier.valueOf(row.getString("tier")));
        if (row.getBoolean("blacklisted")) {
            guest.blacklist(row.getString("blacklist_reason"));
        }
        return guest;
    }
}
