package com.hotel.staff;

import com.hotel.TestHotel;
import com.hotel.billing.IdempotencyKey;
import com.hotel.billing.PaymentMethod;
import com.hotel.booking.Booking;
import com.hotel.booking.BookingOperations;
import com.hotel.booking.BookingRequest;
import com.hotel.booking.TestData;
import com.hotel.common.DomainException;
import com.hotel.guest.Guest;
import com.hotel.room.RoomType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the protection proxy: permissions by role, audit trail, inactive staff, same interface. */
class SecuredBookingServiceTest {

    private TestHotel hotel;
    private BookingRequest request;
    private final Staff priya = new Staff(StaffId.of("S-1"), "Priya", Role.RECEPTIONIST);
    private final Staff meena = new Staff(StaffId.of("S-2"), "Meena", Role.HOUSEKEEPER);
    private final Staff arjun = new Staff(StaffId.of("S-3"), "Arjun", Role.MANAGER);

    @BeforeEach
    void setUp() {
        hotel = new TestHotel();
        hotel.addRoom(101, RoomType.DOUBLE);
        Guest guest = hotel.addGuest("G1");
        request = BookingRequest.builder().guest(guest.id()).stay(TestData.stay(3, 1)).roomType(RoomType.DOUBLE).build();
    }

    private BookingOperations as(Staff staff) {
        return new SecuredBookingService(hotel.bookingService, staff, hotel.audit);
    }

    @Test
    void receptionistCanBookAndIsAudited() {
        Booking booking = as(priya).book(request, PaymentMethod.CARD, IdempotencyKey.random());
        assertEquals(booking, hotel.bookingService.find(booking.id()));
        assertTrue(hotel.audit.entriesBy("Priya").stream().anyMatch(entry -> entry.action().equals("book")));
    }

    @Test
    void housekeeperCannotBook() {
        assertThrows(AccessDeniedException.class,
                () -> as(meena).book(request, PaymentMethod.CARD, IdempotencyKey.random()));
        assertTrue(hotel.bookingService.findAll().isEmpty(), "the real service was never called");
        assertTrue(hotel.audit.entriesBy("Meena").get(0).action().startsWith("DENIED"));
    }

    @Test
    void receptionistCannotMarkNoShowButManagerCan() {
        Booking booking = as(priya).book(request, PaymentMethod.CARD, IdempotencyKey.random());
        assertThrows(AccessDeniedException.class, () -> as(priya).markNoShow(booking.id()));
        // The manager has the permission; the domain rule then refuses because the day is not over yet.
        assertThrows(DomainException.class, () -> as(arjun).markNoShow(booking.id()));
    }

    @Test
    void inactiveStaffCanDoNothing() {
        Staff leaver = new Staff(StaffId.of("S-9"), "Leaver", Role.MANAGER);
        leaver.deactivate();
        assertThrows(AccessDeniedException.class, () -> as(leaver).findAll());
    }

    @Test
    void auditLogCannotBeChangedFromOutside() {
        as(priya).quote(request);
        assertThrows(UnsupportedOperationException.class, () -> hotel.audit.entries().clear());
    }

    @Test
    void blankStaffNameIsRejected() {
        assertThrows(DomainException.class, () -> new Staff(StaffId.of("S-0"), " ", Role.MANAGER));
    }
}
