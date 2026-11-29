package com.hotel.billing;

import com.hotel.booking.BookingId;
import com.hotel.common.DomainException;
import com.hotel.common.Money;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * A booking's running account: everything charged and everything paid or refunded so far.
 * When the guest checks out, the folio is closed and turned into an Invoice.
 */
public final class Folio {

    /** A payment received for this folio. */
    public record Payment(String transactionId, PaymentMethod method, Money amount, Instant at) {
    }

    /** Money given back to the guest, against one earlier payment (chargeTransactionId). */
    public record Refund(String transactionId, String chargeTransactionId, Money amount, Instant at) {
    }

    private final BookingId bookingId;
    private final List<ChargeLine> charges = new ArrayList<>();
    private final List<Payment> payments = new ArrayList<>();
    private final List<Refund> refunds = new ArrayList<>();
    private boolean closed;

    public Folio(BookingId bookingId) {
        this.bookingId = Objects.requireNonNull(bookingId, "bookingId");
    }

    public synchronized void addCharge(ChargeLine line) {
        checkOpen();
        charges.add(Objects.requireNonNull(line));
    }

    /** Replaces the room and tax lines, e.g. after the booking dates were changed. */
    public synchronized void replaceRoomCharges(List<ChargeLine> newRoomAndTaxLines) {
        checkOpen();
        List<ChargeLine> kept = charges.stream().filter(line -> line.type() == ChargeLine.Type.SERVICE).toList();
        Money newTotal = sum(kept).plus(sum(newRoomAndTaxLines));
        if (amountPaid().isGreaterThan(newTotal)) {
            throw new DomainException("The guest has already paid " + amountPaid() + ", more than the new total " + newTotal);
        }
        charges.clear();
        charges.addAll(newRoomAndTaxLines);
        charges.addAll(kept);
    }

    public synchronized void recordPayment(Payment payment) {
        checkOpen();
        // Invariant: the guest never pays more than the total charges
        Money afterPayment = amountPaid().plus(payment.amount());
        if (afterPayment.isGreaterThan(totalCharges())) {
            throw new DomainException("Payment of " + payment.amount() + " would exceed the bill of " + totalCharges());
        }
        payments.add(payment);
    }

    public synchronized void recordRefund(Refund refund) {
        // Invariant: refunds never exceed what was paid
        if (refund.amount().isGreaterThan(amountPaid())) {
            throw new DomainException("Cannot refund " + refund.amount() + ", only " + amountPaid() + " was paid");
        }
        refunds.add(refund);
    }

    /** No more charges or payments after this. */
    public synchronized void close() {
        checkOpen();
        closed = true;
    }

    private void checkOpen() {
        if (closed) {
            throw new DomainException("Folio for booking " + bookingId + " is closed");
        }
    }

    private static Money sum(List<ChargeLine> lines) {
        return lines.stream().map(ChargeLine::amount).reduce(Money.ZERO, Money::plus);
    }

    // ---- queries --------------------------------------------------------------------

    public synchronized Money totalCharges() {
        return sum(charges);
    }

    /** Payments minus refunds. */
    public synchronized Money amountPaid() {
        Money paid = payments.stream().map(Payment::amount).reduce(Money.ZERO, Money::plus);
        Money refunded = refunds.stream().map(Refund::amount).reduce(Money.ZERO, Money::plus);
        return paid.minus(refunded);
    }

    /** How much of one payment has not been refunded yet. */
    public synchronized Money refundableFor(Payment payment) {
        Money refunded = refunds.stream()
                .filter(refund -> refund.chargeTransactionId().equals(payment.transactionId()))
                .map(Refund::amount)
                .reduce(Money.ZERO, Money::plus);
        return payment.amount().minus(refunded);
    }

    public synchronized Money balanceDue() {
        return totalCharges().minus(amountPaid());
    }

    public BookingId bookingId() {
        return bookingId;
    }

    public synchronized List<ChargeLine> charges() {
        return List.copyOf(charges);
    }

    public synchronized List<Payment> payments() {
        return List.copyOf(payments);
    }

    public synchronized List<Refund> refunds() {
        return List.copyOf(refunds);
    }

    public synchronized boolean isClosed() {
        return closed;
    }
}
