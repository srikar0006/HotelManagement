package com.hotel.billing;

import com.hotel.booking.BookingId;
import com.hotel.booking.TestData;
import com.hotel.common.DomainException;
import com.hotel.common.Money;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests Invoice (immutable once final), CreditNote limits, Folio payment rules and Deposit. */
class InvoiceTest {

    private static final BookingId BOOKING = BookingId.of("BK-1");

    private Invoice invoice;

    private ChargeLine line(String text, long rupees) {
        return new ChargeLine(TestData.TODAY, text, ChargeLine.Type.ROOM, Money.rupees(rupees));
    }

    @BeforeEach
    void setUp() {
        invoice = new Invoice("INV-1", BOOKING);
        invoice.addLine(line("Room", 8_000));
        invoice.addLine(line("Laundry", 500));
    }

    @Test
    void finalInvoiceCannotGetNewLines() {
        invoice.finalise(Money.rupees(8_500), TestData.NOW);
        assertTrue(invoice.isFinal());
        assertThrows(DomainException.class, () -> invoice.addLine(line("Minibar", 300)));
        assertEquals(Money.rupees(8_500), invoice.total(), "total is unchanged");
    }

    @Test
    void invoiceCannotBeFinalisedTwice() {
        invoice.finalise(Money.ZERO, TestData.NOW);
        assertThrows(DomainException.class, () -> invoice.finalise(Money.ZERO, TestData.NOW));
    }

    @Test
    void linesCannotBeChangedFromOutside() {
        assertThrows(UnsupportedOperationException.class, () -> invoice.lines().add(line("Hack", 1)));
    }

    @Test
    void paidCannotExceedTotal() {
        assertThrows(DomainException.class, () -> invoice.finalise(Money.rupees(9_000), TestData.NOW));
    }

    @Test
    void emptyInvoiceCannotBeFinalised() {
        Invoice empty = new Invoice("INV-2", BOOKING);
        assertThrows(DomainException.class, () -> empty.finalise(Money.ZERO, TestData.NOW));
    }

    @Test
    void creditNotesOnlyForFinalInvoicesAndNeverAboveTotal() {
        assertThrows(DomainException.class,
                () -> CreditNote.against(invoice, "CN-1", Money.rupees(100), "noise", Money.ZERO, TestData.NOW));

        invoice.finalise(Money.rupees(8_500), TestData.NOW);
        CreditNote note = CreditNote.against(invoice, "CN-1", Money.rupees(500), "AC broken", Money.ZERO, TestData.NOW);
        assertEquals("INV-1", note.invoiceNumber());

        assertThrows(DomainException.class, () -> CreditNote.against(invoice, "CN-2", Money.rupees(8_001),
                "too much", Money.rupees(500), TestData.NOW));
    }

    @Test
    void invalidChargeLinesCannotBeCreated() {
        assertThrows(DomainException.class, () -> line("Free", 0));
        assertThrows(DomainException.class, () -> line(" ", 10));
    }

    @Test
    void folioRejectsOverpaymentAndOverRefund() {
        Folio folio = new Folio(BOOKING);
        folio.addCharge(line("Room", 1_000));
        Folio.Payment payment = new Folio.Payment("T1", PaymentMethod.CARD, Money.rupees(600), TestData.NOW);
        folio.recordPayment(payment);

        assertThrows(DomainException.class, () -> folio.recordPayment(
                new Folio.Payment("T2", PaymentMethod.CARD, Money.rupees(401), TestData.NOW)));
        assertThrows(DomainException.class, () -> folio.recordRefund(
                new Folio.Refund("R1", "T1", Money.rupees(601), TestData.NOW)));
        assertEquals(Money.rupees(400), folio.balanceDue());
    }

    @Test
    void depositIs30PercentRoundedHalfUp() {
        assertEquals(Money.rupees(3_000), Deposit.requiredFor(Money.rupees(10_000)).amount());
        // 30% of 5 paise = 1.5 paise -> 2 paise
        assertEquals(Money.ofPaise(2), Deposit.requiredFor(Money.ofPaise(5)).amount());
    }
}
