package com.hotel.api.controllers;

import com.hotel.api.StaffGuard;
import com.hotel.api.auth.AuthInterceptor;
import com.hotel.api.dto.BookingDto;
import com.hotel.api.dto.GuestDto;
import com.hotel.api.dto.RegisterGuestRequest;
import com.hotel.booking.BookingRepository;
import com.hotel.common.NotFoundException;
import com.hotel.guest.Guest;
import com.hotel.guest.GuestId;
import com.hotel.guest.GuestRepository;
import com.hotel.staff.Role;
import com.hotel.staff.Staff;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.Clock;
import java.util.List;

/**
 * Guests: list, look up, register, and see a guest's bookings.
 */
@RestController
@RequestMapping("/api/guests")
public class GuestController {

    private final GuestRepository guests;
    private final BookingRepository bookings;
    private final StaffGuard guard;
    private final Clock clock;

    public GuestController(GuestRepository guests, BookingRepository bookings, StaffGuard guard, Clock clock) {
        this.guests = guests;
        this.bookings = bookings;
        this.guard = guard;
        this.clock = clock;
    }

    @GetMapping
    public List<GuestDto> all(@RequestAttribute(AuthInterceptor.STAFF) Staff staff) {
        guard.require(staff, Role.Permission.VIEW_BOOKINGS, "list guests");
        return guests.findAll().stream().map(GuestDto::from).toList();
    }

    @GetMapping("/{id}")
    public GuestDto one(@RequestAttribute(AuthInterceptor.STAFF) Staff staff, @PathVariable String id) {
        guard.require(staff, Role.Permission.VIEW_BOOKINGS, "view guest");
        return GuestDto.from(find(id));
    }

    @GetMapping("/{id}/bookings")
    public List<BookingDto> bookings(@RequestAttribute(AuthInterceptor.STAFF) Staff staff, @PathVariable String id) {
        guard.require(staff, Role.Permission.VIEW_BOOKINGS, "view guest bookings");
        return bookings.findByGuest(find(id).id()).stream().map(BookingDto::from).toList();
    }

    @PostMapping
    public ResponseEntity<GuestDto> register(@RequestAttribute(AuthInterceptor.STAFF) Staff staff,
                                             @RequestBody RegisterGuestRequest body) {
        guard.require(staff, Role.Permission.MANAGE_GUESTS, "register guest");
        Guest guest = body.toGuest(clock);
        guests.save(guest);
        return ResponseEntity.created(URI.create("/api/guests/" + guest.id())).body(GuestDto.from(guest));
    }

    private Guest find(String id) {
        return guests.findById(GuestId.of(id)).orElseThrow(() -> new NotFoundException("No guest with id " + id));
    }
}
