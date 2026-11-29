package com.hotel.booking;

import com.hotel.common.DateRange;
import com.hotel.common.DomainException;
import com.hotel.common.Money;
import com.hotel.guest.GuestId;
import com.hotel.notification.DomainEvent;
import com.hotel.room.RoomId;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * One reservation of one room by one guest for one stay. The status only changes through
 * behaviour methods (confirm, checkIn, ...) that follow the BookingStatus state machine.
 */
public final class Booking {

    private final BookingId id;
    private final GuestId guestId;
    private final RatePlan ratePlan;
    private final Instant createdAt;
    private final RoomHold hold;
    private BookedRoom room;
    private DateRange stay;
    private Money roomCharge;
    private Money tax;
    private BookingStatus status;
    private String cancellationReason;
    /** Increases on every save; used for optimistic locking in the JDBC repository. */
    private long version;
    /** Events raised since the last save; the repository delivers them when it saves. */
    private final List<DomainEvent> recordedEvents = new ArrayList<>();

    private Booking(BookingId id, GuestId guestId, BookedRoom room, DateRange stay, RatePlan ratePlan,
                    Money roomCharge, Money tax, BookingStatus status, RoomHold hold, Instant createdAt,
                    String cancellationReason, long version) {
        this.id = Objects.requireNonNull(id, "id");
        this.guestId = Objects.requireNonNull(guestId, "guestId");
        this.room = Objects.requireNonNull(room, "room");
        this.stay = Objects.requireNonNull(stay, "stay");
        this.ratePlan = Objects.requireNonNull(ratePlan, "ratePlan");
        this.roomCharge = Objects.requireNonNull(roomCharge, "roomCharge");
        this.tax = Objects.requireNonNull(tax, "tax");
        this.status = Objects.requireNonNull(status, "status");
        this.hold = Objects.requireNonNull(hold, "hold");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.cancellationReason = cancellationReason;
        this.version = version;

        // Invariant: a PENDING booking always has an unreleased hold, and any other booking's hold is released
        if ((status == BookingStatus.PENDING) == hold.isReleased()) {
            throw new DomainException("Booking " + id + " is " + status + " but its hold released=" + hold.isReleased());
        }
    }

    /** Creates a new PENDING booking that holds its room for 10 minutes from now. */
    public static Booking create(BookingId id, GuestId guestId, BookedRoom room, DateRange stay, RatePlan ratePlan,
                                 Money roomCharge, Money tax, Instant now) {
        return new Booking(id, guestId, room, stay, ratePlan, roomCharge, tax,
                BookingStatus.PENDING, RoomHold.startAt(now), now, null, 0);
    }

    /** Re-creates a booking exactly as it was stored, e.g. by a database repository. */
    public static Booking restore(BookingId id, GuestId guestId, BookedRoom room, DateRange stay, RatePlan ratePlan,
                                  Money roomCharge, Money tax, BookingStatus status, RoomHold hold,
                                  Instant createdAt, String cancellationReason, long version) {
        return new Booking(id, guestId, room, stay, ratePlan, roomCharge, tax, status, hold,
                createdAt, cancellationReason, version);
    }

    // ---- state changes ----------------------------------------------------------

    /** The deposit was paid: the booking is now firm and the hold is no longer needed. */
    public void confirm() {
        moveTo(BookingStatus.CONFIRMED);
        hold.release();
    }

    /** Cancels a PENDING or CONFIRMED booking, releasing the hold if there still is one. */
    public void cancel(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new DomainException("A cancellation reason is required");
        }
        boolean wasPending = status == BookingStatus.PENDING;
        moveTo(BookingStatus.CANCELLED);
        if (wasPending) {
            hold.release();
        }
        cancellationReason = reason;
    }

    /** Cancels the booking if it is still PENDING and its 10-minute hold has run out. Returns true if it did. */
    public boolean expireHoldIfDue(Instant now) {
        if (status == BookingStatus.PENDING && hold.isExpiredAt(now)) {
            cancel("Room hold expired before the deposit was paid");
            return true;
        }
        return false;
    }

    /** The guest arrives. Allowed from the check-in date until the last night of the stay. */
    public void checkIn(LocalDate today) {
        requireCanMoveTo(BookingStatus.CHECKED_IN); // the state rule first: it gives the clearest message
        // Invariant: a guest can only check in during their own stay
        if (!stay.containsNight(today)) {
            throw new DomainException("Booking " + id + " can only check in between " + DateRange.format(stay.checkIn())
                    + " and " + DateRange.format(stay.checkOut().minusDays(1)) + ", not on " + DateRange.format(today));
        }
        moveTo(BookingStatus.CHECKED_IN);
    }

    public void checkOut() {
        moveTo(BookingStatus.CHECKED_OUT);
    }

    /** The guest never arrived. Only possible once the check-in day is over. */
    public void markNoShow(LocalDate today) {
        requireCanMoveTo(BookingStatus.NO_SHOW);
        if (!today.isAfter(stay.checkIn())) {
            throw new DomainException("Booking " + id + " cannot be a no-show before " + DateRange.format(stay.checkIn()) + " is over");
        }
        moveTo(BookingStatus.NO_SHOW);
    }

    /** Changes dates/room/price of a booking that has not started yet. */
    public void modify(BookedRoom newRoom, DateRange newStay, Money newRoomCharge, Money newTax) {
        // Invariant: only bookings that have not started (PENDING or CONFIRMED) can be changed
        if (status != BookingStatus.PENDING && status != BookingStatus.CONFIRMED) {
            throw new DomainException("Booking " + id + " is " + status + " and can no longer be changed");
        }
        this.room = Objects.requireNonNull(newRoom, "newRoom");
        this.stay = Objects.requireNonNull(newStay, "newStay");
        this.roomCharge = Objects.requireNonNull(newRoomCharge, "newRoomCharge");
        this.tax = Objects.requireNonNull(newTax, "newTax");
    }

    /**
     * Raises a domain event. Package-private: only BookingService (same package) may do this.
     * The event is not sent yet; the repository sends or stores it when the booking is saved.
     */
    void record(DomainEvent event) {
        recordedEvents.add(Objects.requireNonNull(event));
    }

    /** For repositories: returns the events raised since the last save and forgets them. */
    public List<DomainEvent> pullRecordedEvents() {
        List<DomainEvent> events = List.copyOf(recordedEvents);
        recordedEvents.clear();
        return events;
    }

    /** Called by a repository after it has stored this booking: moves to the next version number. */
    public void markPersisted() {
        version++;
    }

    private void moveTo(BookingStatus next) {
        requireCanMoveTo(next);
        status = next;
    }

    private void requireCanMoveTo(BookingStatus next) {
        // Invariant: status only follows the arrows of the BookingStatus state machine
        if (!status.canMoveTo(next)) {
            throw new DomainException("Booking " + id + " cannot go from " + status + " to " + next);
        }
    }

    // ---- queries ------------------------------------------------------------------

    /** True if this booking is active and uses the given room on at least one night of the given stay. */
    public boolean blocks(RoomId roomId, DateRange otherStay) {
        return status.isActive() && room.roomId().equals(roomId) && stay.overlaps(otherStay);
    }

    public boolean isActive() {
        return status.isActive();
    }

    /** Price including tax. */
    public Money total() {
        return roomCharge.plus(tax);
    }

    public BookingId id() {
        return id;
    }

    public GuestId guestId() {
        return guestId;
    }

    public BookedRoom room() {
        return room;
    }

    public RoomId roomId() {
        return room.roomId();
    }

    public DateRange stay() {
        return stay;
    }

    public RatePlan ratePlan() {
        return ratePlan;
    }

    /** Room price after discounts, before tax. */
    public Money roomCharge() {
        return roomCharge;
    }

    public Money tax() {
        return tax;
    }

    public BookingStatus status() {
        return status;
    }

    public RoomHold hold() {
        return hold;
    }

    public Instant createdAt() {
        return createdAt;
    }

    /** Why the booking was cancelled, or an empty string. */
    public String cancellationReason() {
        return cancellationReason == null ? "" : cancellationReason;
    }

    public long version() {
        return version;
    }

    // ---- identity -----------------------------------------------------------------

    /** Two Booking objects are the same booking if they have the same ID. */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Booking other)) return false;
        return id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "Booking " + id + " [" + status + "] room " + room.roomNumber() + ", " + stay + ", total " + total();
    }
}
