package com.hotel.guest;

import java.util.List;
import java.util.Optional;

/**
 * Port for storing and finding guests. Implementations live in com.hotel.infrastructure.
 */
public interface GuestRepository {

    /**
     * Saves a new guest or updates an existing one.
     * Contract: throws DomainException if a DIFFERENT guest already uses the same email.
     */
    void save(Guest guest);

    Optional<Guest> findById(GuestId id);

    Optional<Guest> findByEmail(Email email);

    List<Guest> findAll();
}
