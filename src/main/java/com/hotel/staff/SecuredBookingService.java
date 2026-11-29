package com.hotel.staff;

import com.hotel.audit.AuditLog;
import com.hotel.billing.IdempotencyKey;
import com.hotel.billing.PaymentMethod;
import com.hotel.booking.Booking;
import com.hotel.booking.BookingId;
import com.hotel.booking.BookingOperations;
import com.hotel.booking.BookingRequest;
import com.hotel.common.DateRange;
import com.hotel.pricing.PriceQuote;
import com.hotel.room.Room;
import com.hotel.room.RoomSearchCriteria;

import java.util.List;
import java.util.Objects;

/**
 * Protection Proxy around BookingOperations: before each call it checks the staff member's
 * permission and writes an audit entry, then passes the call on. Same interface, extra checks.
 */
public final class SecuredBookingService implements BookingOperations {

    private final BookingOperations target;
    private final Staff staff;
    private final AuditLog audit;

    public SecuredBookingService(BookingOperations target, Staff staff, AuditLog audit) {
        this.target = Objects.requireNonNull(target);
        this.staff = Objects.requireNonNull(staff);
        this.audit = Objects.requireNonNull(audit);
    }

    @Override
    public List<Room> searchAvailable(RoomSearchCriteria criteria) {
        requirePermission(Role.Permission.QUOTE, "search rooms");
        return target.searchAvailable(criteria);
    }

    @Override
    public PriceQuote quote(BookingRequest request) {
        check(Role.Permission.QUOTE, "quote", request.stay().toString());
        return target.quote(request);
    }

    @Override
    public Booking book(BookingRequest request, PaymentMethod depositMethod, IdempotencyKey key) {
        check(Role.Permission.BOOK, "book", "guest " + request.guestId() + ", " + request.stay());
        return target.book(request, depositMethod, key);
    }

    @Override
    public Booking modify(BookingId id, DateRange newStay) {
        check(Role.Permission.MODIFY, "modify", id + " to " + newStay);
        return target.modify(id, newStay);
    }

    @Override
    public Booking cancel(BookingId id, String reason) {
        check(Role.Permission.CANCEL, "cancel", id + ": " + reason);
        return target.cancel(id, reason);
    }

    @Override
    public Booking checkIn(BookingId id) {
        check(Role.Permission.CHECK_IN_OUT, "check-in", id.toString());
        return target.checkIn(id);
    }

    @Override
    public Booking checkOut(BookingId id) {
        check(Role.Permission.CHECK_IN_OUT, "check-out", id.toString());
        return target.checkOut(id);
    }

    @Override
    public Booking markNoShow(BookingId id) {
        check(Role.Permission.MARK_NO_SHOW, "no-show", id.toString());
        return target.markNoShow(id);
    }

    @Override
    public Booking find(BookingId id) {
        requirePermission(Role.Permission.VIEW_BOOKINGS, "view booking");
        return target.find(id);
    }

    @Override
    public List<Booking> findAll() {
        requirePermission(Role.Permission.VIEW_BOOKINGS, "list bookings");
        return target.findAll();
    }

    /** Permission check + audit line for actions that change something. */
    private void check(Role.Permission permission, String action, String details) {
        requirePermission(permission, action);
        audit.record(staff.name(), action, details);
    }

    private void requirePermission(Role.Permission permission, String action) {
        if (!staff.can(permission)) {
            audit.record(staff.name(), "DENIED " + action, "missing permission " + permission);
            throw new AccessDeniedException(staff.name() + " (" + staff.role() + ") is not allowed to " + action);
        }
    }
}
