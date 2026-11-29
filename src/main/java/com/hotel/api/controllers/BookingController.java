package com.hotel.api.controllers;

import com.hotel.api.StaffGuard;
import com.hotel.api.auth.AuthInterceptor;
import com.hotel.api.dto.BookingDto;
import com.hotel.api.dto.BookingRequestDto;
import com.hotel.api.dto.CancelRequest;
import com.hotel.api.dto.ModifyDatesRequest;
import com.hotel.billing.IdempotencyKey;
import com.hotel.booking.Booking;
import com.hotel.booking.BookingId;
import com.hotel.booking.BookingStatus;
import com.hotel.staff.Staff;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

/**
 * Booking life cycle. Every call goes through the SecuredBookingService proxy for the logged-in staff.
 */
@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final StaffGuard guard;

    public BookingController(StaffGuard guard) {
        this.guard = guard;
    }

    /** All bookings, optionally only one status: /api/bookings?status=CONFIRMED */
    @GetMapping
    public List<BookingDto> list(@RequestAttribute(AuthInterceptor.STAFF) Staff staff,
                                 @RequestParam(required = false) BookingStatus status) {
        return guard.bookingsFor(staff).findAll().stream()
                .filter(booking -> status == null || booking.status() == status)
                .map(BookingDto::from)
                .toList();
    }

    @GetMapping("/{id}")
    public BookingDto one(@RequestAttribute(AuthInterceptor.STAFF) Staff staff, @PathVariable String id) {
        return BookingDto.from(guard.bookingsFor(staff).find(BookingId.of(id)));
    }

    /** Books and pays the 30% deposit. The Idempotency-Key header makes a repeated request safe. */
    @PostMapping
    public ResponseEntity<BookingDto> create(@RequestAttribute(AuthInterceptor.STAFF) Staff staff,
                                             @RequestHeader("Idempotency-Key") String idempotencyKey,
                                             @RequestBody BookingRequestDto body) {
        Booking booking = guard.bookingsFor(staff)
                .book(body.toDomain(), body.depositMethodOrDefault(), IdempotencyKey.of(idempotencyKey));
        return ResponseEntity.created(URI.create("/api/bookings/" + booking.id())).body(BookingDto.from(booking));
    }

    @PatchMapping("/{id}/dates")
    public BookingDto changeDates(@RequestAttribute(AuthInterceptor.STAFF) Staff staff, @PathVariable String id,
                                  @RequestBody ModifyDatesRequest body) {
        return BookingDto.from(guard.bookingsFor(staff).modify(BookingId.of(id), body.toStay()));
    }

    @PostMapping("/{id}/cancel")
    public BookingDto cancel(@RequestAttribute(AuthInterceptor.STAFF) Staff staff, @PathVariable String id,
                             @RequestBody(required = false) CancelRequest body) {
        String reason = body == null || body.reason() == null || body.reason().isBlank()
                ? "Cancelled by " + staff.name() : body.reason();
        return BookingDto.from(guard.bookingsFor(staff).cancel(BookingId.of(id), reason));
    }

    @PostMapping("/{id}/check-in")
    public BookingDto checkIn(@RequestAttribute(AuthInterceptor.STAFF) Staff staff, @PathVariable String id) {
        return BookingDto.from(guard.bookingsFor(staff).checkIn(BookingId.of(id)));
    }

    @PostMapping("/{id}/check-out")
    public BookingDto checkOut(@RequestAttribute(AuthInterceptor.STAFF) Staff staff, @PathVariable String id) {
        return BookingDto.from(guard.bookingsFor(staff).checkOut(BookingId.of(id)));
    }

    @PostMapping("/{id}/no-show")
    public BookingDto noShow(@RequestAttribute(AuthInterceptor.STAFF) Staff staff, @PathVariable String id) {
        return BookingDto.from(guard.bookingsFor(staff).markNoShow(BookingId.of(id)));
    }
}
