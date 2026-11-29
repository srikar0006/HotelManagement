package com.hotel.billing;

import com.hotel.booking.BookingId;
import com.hotel.common.DomainException;
import com.hotel.common.Money;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The final bill. Lines can be added while it is a DRAFT; once finalised it can never change.
 * Mistakes after that are corrected only with a CreditNote.
 */
public final class Invoice {

    public enum Status { DRAFT, FINAL }

    private final String number;
    private final BookingId bookingId;
    private final List<ChargeLine> lines = new ArrayList<>();
    private Status status = Status.DRAFT;
    private Money amountPaid = Money.ZERO;
    private Instant finalisedAt;

    public Invoice(String number, BookingId bookingId) {
        if (number == null || number.isBlank()) {
            throw new DomainException("An invoice needs a number");
        }
        this.number = number;
        this.bookingId = Objects.requireNonNull(bookingId, "bookingId");
    }

    public void addLine(ChargeLine line) {
        checkDraft();
        lines.add(Objects.requireNonNull(line));
    }

    /** Locks the invoice for ever, recording how much the guest paid. */
    public void finalise(Money paid, Instant now) {
        checkDraft();
        if (lines.isEmpty()) {
            throw new DomainException("Cannot finalise invoice " + number + " without any lines");
        }
        // Invariant: the amount paid never exceeds the invoice total
        if (paid.isGreaterThan(total())) {
            throw new DomainException("Paid " + paid + " is more than invoice total " + total());
        }
        this.amountPaid = paid;
        this.finalisedAt = Objects.requireNonNull(now);
        this.status = Status.FINAL;
    }

    private void checkDraft() {
        // Invariant: a FINAL invoice is immutable
        if (status == Status.FINAL) {
            throw new DomainException("Invoice " + number + " is final and cannot be changed; issue a credit note");
        }
    }

    public Money total() {
        return lines.stream().map(ChargeLine::amount).reduce(Money.ZERO, Money::plus);
    }

    public Money balanceDue() {
        return total().minus(amountPaid);
    }

    public boolean isFinal() {
        return status == Status.FINAL;
    }

    public String number() {
        return number;
    }

    public BookingId bookingId() {
        return bookingId;
    }

    public List<ChargeLine> lines() {
        return List.copyOf(lines);
    }

    public Status status() {
        return status;
    }

    public Money amountPaid() {
        return amountPaid;
    }

    /** When it was finalised, or null while still a draft. */
    public Instant finalisedAt() {
        return finalisedAt;
    }

    @Override
    public String toString() {
        StringBuilder text = new StringBuilder("Invoice " + number + " (" + status + ") for booking " + bookingId);
        for (ChargeLine line : lines) {
            text.append(System.lineSeparator()).append("  ").append(line);
        }
        text.append(System.lineSeparator()).append("  TOTAL ").append(total())
                .append(", paid ").append(amountPaid).append(", due ").append(balanceDue());
        return text.toString();
    }
}
