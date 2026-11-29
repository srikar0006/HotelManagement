package com.hotel.api;

import com.hotel.audit.AuditLog;
import com.hotel.booking.BookingOperations;
import com.hotel.booking.BookingService;
import com.hotel.staff.AccessDeniedException;
import com.hotel.staff.Role;
import com.hotel.staff.SecuredBookingService;
import com.hotel.staff.Staff;
import org.springframework.stereotype.Component;

/**
 * Gives controllers the permission-checked view of the system for the logged-in staff member.
 * Booking calls go through the SecuredBookingService proxy; other services use require().
 */
@Component
public class StaffGuard {

    private final BookingService bookingService;
    private final AuditLog audit;

    public StaffGuard(BookingService bookingService, AuditLog audit) {
        this.bookingService = bookingService;
        this.audit = audit;
    }

    /** BookingOperations that checks this staff member's permissions and audits every change. */
    public BookingOperations bookingsFor(Staff staff) {
        return new SecuredBookingService(bookingService, staff, audit);
    }

    /** Throws AccessDeniedException (HTTP 403) unless the staff member may do this. */
    public void require(Staff staff, Role.Permission permission, String action) {
        if (!staff.can(permission)) {
            audit.record(staff.name(), "DENIED " + action, "missing permission " + permission);
            throw new AccessDeniedException(staff.name() + " (" + staff.role() + ") is not allowed to " + action);
        }
        audit.record(staff.name(), action, "");
    }
}
