package com.hotel.billing;

import com.hotel.TestHotel;
import com.hotel.booking.Booking;
import com.hotel.booking.BookingRequest;
import com.hotel.booking.TestData;
import com.hotel.common.DomainException;
import com.hotel.common.Money;
import com.hotel.infrastructure.payment.FakePaymentGateway;
import com.hotel.room.RoomType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Tests PaymentSplit (parts sum exactly) and that a half-failed split payment is undone. */
class PaymentSplitTest {

    private static PaymentSplit.Part part(PaymentMethod method, long rupees) {
        return new PaymentSplit.Part(method, Money.rupees(rupees));
    }

    @Test
    void partsMustAddUpExactly() {
        assertThrows(DomainException.class, () -> new PaymentSplit(Money.rupees(5_000),
                List.of(part(PaymentMethod.UPI, 3_000), part(PaymentMethod.CARD, 1_999))));
        assertThrows(DomainException.class, () -> new PaymentSplit(Money.rupees(5_000),
                List.of(part(PaymentMethod.UPI, 3_000), part(PaymentMethod.CARD, 2_001))));
    }

    @Test
    void exactSplitIsAccepted() {
        PaymentSplit split = new PaymentSplit(Money.rupees(5_000),
                List.of(part(PaymentMethod.UPI, 3_000), part(PaymentMethod.CARD, 2_000)));
        assertEquals(2, split.parts().size());
    }

    @Test
    void emptyOrZeroPartsAreRejected() {
        assertThrows(DomainException.class, () -> new PaymentSplit(Money.rupees(1), List.of()));
        assertThrows(DomainException.class, () -> part(PaymentMethod.CASH, 0));
    }

    @Test
    void evenSplitGivesLeftoverPaiseToFirstPart() {
        PaymentSplit split = PaymentSplit.evenly(Money.rupees(100),
                List.of(PaymentMethod.UPI, PaymentMethod.CARD, PaymentMethod.CASH));
        assertEquals(Money.ofPaise(3_334), split.parts().get(0).amount());
        assertEquals(Money.ofPaise(3_333), split.parts().get(2).amount());
    }

    @Test
    void failedSecondPartRefundsTheFirst() {
        FakePaymentGateway gateway = FakePaymentGateway.reliable();
        TestHotel hotel = new TestHotel(TestData.CLOCK, gateway);
        hotel.addRoom(101, RoomType.DOUBLE);
        var guest = hotel.addGuest("G1");
        Booking booking = hotel.book(BookingRequest.builder().guest(guest.id()).stay(TestData.stay(3, 1))
                .roomType(RoomType.DOUBLE).build());
        Money paidBefore = hotel.billing.amountPaid(booking.id());
        Money capturedBefore = gateway.capturedTotal();

        gateway.declineMethod(PaymentMethod.CARD);
        Money due = hotel.billing.balanceDue(booking.id());
        Money half = due.allocate(2).get(0);
        PaymentSplit split = new PaymentSplit(due, List.of(
                new PaymentSplit.Part(PaymentMethod.UPI, half),
                new PaymentSplit.Part(PaymentMethod.CARD, due.minus(half))));

        PaymentResult result = hotel.billing.pay(booking.id(), split, IdempotencyKey.random());

        assertFalse(result.isSuccess());
        assertEquals(paidBefore, hotel.billing.amountPaid(booking.id()), "nothing recorded on the folio");
        assertEquals(capturedBefore, gateway.capturedTotal(), "the UPI part was refunded");
    }
}
