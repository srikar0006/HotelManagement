package com.hotel.billing;

import com.hotel.booking.Booking;
import com.hotel.booking.BookingId;
import com.hotel.common.DateRange;
import com.hotel.common.DomainException;
import com.hotel.common.Money;
import com.hotel.common.NotFoundException;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Keeps each booking's folio, takes payments through the gateway, and produces invoices and
 * credit notes. A split payment that fails half-way is undone (refunded) - all or nothing.
 */
public class BillingService {

    private final PaymentGateway gateway;
    private final Clock clock;
    private final Map<BookingId, Folio> folios = new ConcurrentHashMap<>();
    private final Map<BookingId, Invoice> invoices = new ConcurrentHashMap<>();
    private final Map<BookingId, List<CreditNote>> creditNotes = new ConcurrentHashMap<>();
    /** Results of finished payments, so repeating a request with the same key changes nothing. */
    private final Map<IdempotencyKey, PaymentResult> finishedPayments = new ConcurrentHashMap<>();
    private final AtomicLong invoiceCounter = new AtomicLong(1000);
    private final AtomicLong creditNoteCounter = new AtomicLong(1000);

    public BillingService(PaymentGateway gateway, Clock clock) {
        this.gateway = Objects.requireNonNull(gateway);
        this.clock = Objects.requireNonNull(clock);
    }

    /** Starts the folio for a new booking with its room and tax lines. */
    public Folio openFolio(Booking booking) {
        Folio folio = new Folio(booking.id());
        roomLines(booking).forEach(folio::addCharge);
        if (folios.putIfAbsent(booking.id(), folio) != null) {
            throw new DomainException("Booking " + booking.id() + " already has a folio");
        }
        return folio;
    }

    /** Updates room and tax lines after a booking was modified. */
    public void repriceRoom(Booking booking) {
        folio(booking.id()).replaceRoomCharges(roomLines(booking));
    }

    /**
     * Takes a payment, possibly split over several methods. All parts succeed or none do: if a
     * part fails, the parts already taken are refunded (compensation) and the failure is returned.
     */
    public PaymentResult pay(BookingId bookingId, PaymentSplit split, IdempotencyKey key) {
        Folio folio = folio(bookingId);
        // One payment at a time per folio, so the same key cannot be processed twice in parallel.
        synchronized (folio) {
            PaymentResult earlier = finishedPayments.get(key);
            if (earlier != null) {
                return earlier;
            }
            if (split.total().isGreaterThan(folio.balanceDue())) {
                throw new DomainException("Payment of " + split.total() + " is more than the balance due of "
                        + folio.balanceDue());
            }
            PaymentResult result = chargeAllParts(folio, split, key);
            finishedPayments.put(key, result);
            return result;
        }
    }

    private PaymentResult chargeAllParts(Folio folio, PaymentSplit split, IdempotencyKey key) {
        List<Folio.Payment> taken = new ArrayList<>();
        for (int i = 0; i < split.parts().size(); i++) {
            PaymentSplit.Part part = split.parts().get(i);
            PaymentResult result = gateway.charge(key.derive("part-" + i), part.amount(), part.method());
            if (!(result instanceof PaymentResult.Success success)) {
                undo(taken, key);
                return result;
            }
            taken.add(new Folio.Payment(success.transactionId(), part.method(), part.amount(), clock.instant()));
        }
        taken.forEach(folio::recordPayment);
        String transactionIds = String.join("+", taken.stream().map(Folio.Payment::transactionId).toList());
        return new PaymentResult.Success(transactionIds, split.total());
    }

    /** Compensation: give back every part that was already charged. */
    private void undo(List<Folio.Payment> taken, IdempotencyKey key) {
        for (int i = 0; i < taken.size(); i++) {
            Folio.Payment payment = taken.get(i);
            gateway.refund(key.derive("undo-" + i), payment.transactionId(), payment.amount());
        }
    }

    public void addServiceCharge(BookingId bookingId, String description, Money amount) {
        folio(bookingId).addCharge(new ChargeLine(LocalDate.now(clock), description, ChargeLine.Type.SERVICE, amount));
    }

    /** Closes the folio and issues the final, unchangeable invoice. */
    public Invoice finaliseInvoice(BookingId bookingId) {
        Folio folio = folio(bookingId);
        folio.close();
        Invoice invoice = new Invoice("INV-" + invoiceCounter.incrementAndGet(), bookingId);
        folio.charges().forEach(invoice::addLine);
        invoice.finalise(folio.amountPaid(), clock.instant());
        invoices.put(bookingId, invoice);
        return invoice;
    }

    /** Corrects a final invoice by issuing a credit note (the invoice itself never changes). */
    public CreditNote issueCreditNote(BookingId bookingId, Money amount, String reason) {
        Invoice invoice = invoice(bookingId)
                .orElseThrow(() -> new NotFoundException("Booking " + bookingId + " has no invoice yet"));
        List<CreditNote> existing = creditNotes(bookingId);
        Money alreadyCredited = existing.stream().map(CreditNote::amount).reduce(Money.ZERO, Money::plus);
        CreditNote note = CreditNote.against(invoice, "CN-" + creditNoteCounter.incrementAndGet(), amount, reason,
                alreadyCredited, clock.instant());
        creditNotes.computeIfAbsent(bookingId, id -> new ArrayList<>()).add(note);
        return note;
    }

    /** Records a refund that RefundService made through the gateway. */
    void recordRefund(BookingId bookingId, Folio.Refund refund) {
        folio(bookingId).recordRefund(refund);
    }

    // ---- queries --------------------------------------------------------------------

    public Folio folio(BookingId bookingId) {
        Folio folio = folios.get(bookingId);
        if (folio == null) {
            throw new NotFoundException("No folio for booking " + bookingId);
        }
        return folio;
    }

    public boolean hasFolio(BookingId bookingId) {
        return folios.containsKey(bookingId);
    }

    public Money amountPaid(BookingId bookingId) {
        return folio(bookingId).amountPaid();
    }

    public Money balanceDue(BookingId bookingId) {
        return folio(bookingId).balanceDue();
    }

    public Optional<Invoice> invoice(BookingId bookingId) {
        return Optional.ofNullable(invoices.get(bookingId));
    }

    public List<CreditNote> creditNotes(BookingId bookingId) {
        return List.copyOf(creditNotes.getOrDefault(bookingId, List.of()));
    }

    // ---- helpers --------------------------------------------------------------------

    private List<ChargeLine> roomLines(Booking booking) {
        LocalDate today = LocalDate.now(clock);
        String room = "Room " + booking.room().roomNumber() + " (" + booking.room().roomType() + "), "
                + booking.stay().numberOfNights() + " night(s) from " + DateRange.format(booking.stay().checkIn());
        List<ChargeLine> lines = new ArrayList<>();
        lines.add(new ChargeLine(today, room, ChargeLine.Type.ROOM, booking.roomCharge()));
        if (!booking.tax().isZero()) {
            lines.add(new ChargeLine(today, "GST on room", ChargeLine.Type.TAX, booking.tax()));
        }
        return lines;
    }
}
