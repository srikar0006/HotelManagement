package com.hotel.infrastructure.memory;

import com.hotel.common.DomainException;
import com.hotel.guest.Email;
import com.hotel.guest.Guest;
import com.hotel.guest.GuestId;
import com.hotel.guest.GuestRepository;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps guests in a thread-safe map. Data is lost when the program stops.
 */
public final class InMemoryGuestRepository implements GuestRepository {

    private final Map<GuestId, Guest> guests = new ConcurrentHashMap<>();

    @Override
    public synchronized void save(Guest guest) {
        // Invariant: two different guests never share an email address
        Optional<Guest> sameEmail = findByEmail(guest.email());
        if (sameEmail.isPresent() && !sameEmail.get().equals(guest)) {
            throw new DomainException("Email " + guest.email() + " is already registered");
        }
        guests.put(guest.id(), guest);
    }

    @Override
    public Optional<Guest> findById(GuestId id) {
        return Optional.ofNullable(guests.get(id));
    }

    @Override
    public Optional<Guest> findByEmail(Email email) {
        return guests.values().stream().filter(guest -> guest.email().equals(email)).findFirst();
    }

    @Override
    public List<Guest> findAll() {
        return guests.values().stream().sorted(Comparator.comparing(Guest::name)).toList();
    }
}
