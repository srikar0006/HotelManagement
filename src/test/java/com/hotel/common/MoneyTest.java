package com.hotel.common;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the Money value object: no negative money, exact paise arithmetic, round half up. */
class MoneyTest {

    @Test
    void negativeMoneyCannotBeCreated() {
        assertThrows(DomainException.class, () -> new Money(-1));
        assertThrows(DomainException.class, () -> Money.rupees(-5));
    }

    @Test
    void rupeesAreStoredAsPaise() {
        assertEquals(250_000, Money.rupees(2500).paise());
    }

    @Test
    void plusAddsExactly() {
        assertEquals(Money.ofPaise(1050), Money.rupees(10).plus(Money.ofPaise(50)));
    }

    @Test
    void minusSubtractsExactly() {
        assertEquals(Money.ofPaise(950), Money.rupees(10).minus(Money.ofPaise(50)));
    }

    @Test
    void minusThrowsIfResultWouldBeNegative() {
        assertThrows(DomainException.class, () -> Money.rupees(10).minus(Money.rupees(11)));
    }

    @Test
    void timesMultiplies() {
        assertEquals(Money.rupees(7500), Money.rupees(2500).times(3));
    }

    @Test
    void timesRejectsNegativeFactor() {
        assertThrows(DomainException.class, () -> Money.rupees(1).times(-1));
    }

    @Test
    void plusPercentAddsSurcharge() {
        assertEquals(Money.rupees(4800), Money.rupees(4000).plusPercent(20));
    }

    @Test
    void minusPercentTakesDiscount() {
        assertEquals(Money.rupees(2250), Money.rupees(2500).minusPercent(10));
    }

    @Test
    void minusPercentAbove100IsRejected() {
        assertThrows(DomainException.class, () -> Money.rupees(100).minusPercent(101));
    }

    @Test
    void percentRoundsHalfUp() {
        // 15% of 5 paise = 0.75 paise -> rounds up to 1
        assertEquals(Money.ofPaise(1), Money.ofPaise(5).percent(15));
        // 10% of 5 paise = 0.5 paise -> exactly half, rounds up to 1
        assertEquals(Money.ofPaise(1), Money.ofPaise(5).percent(10));
        // 10% of 4 paise = 0.4 paise -> rounds down to 0
        assertEquals(Money.ZERO, Money.ofPaise(4).percent(10));
    }

    @Test
    void allocateGivesRemainderToFirstParts() {
        List<Money> parts = Money.rupees(10).allocate(3);
        assertEquals(List.of(Money.ofPaise(334), Money.ofPaise(333), Money.ofPaise(333)), parts);
    }

    @Test
    void allocatedPartsAlwaysSumToOriginal() {
        Money total = Money.ofPaise(100_007);
        Money sum = Money.ZERO;
        for (Money part : total.allocate(7)) {
            sum = sum.plus(part);
        }
        assertEquals(total, sum);
    }

    @Test
    void allocateRejectsZeroParts() {
        assertThrows(DomainException.class, () -> Money.rupees(10).allocate(0));
    }

    @Test
    void divideRoundsHalfUp() {
        assertEquals(Money.ofPaise(333), Money.rupees(10).divide(3));
        assertEquals(Money.ofPaise(2), Money.ofPaise(3).divide(2)); // 1.5 paise -> 2
        assertThrows(DomainException.class, () -> Money.rupees(1).divide(0));
    }

    @Test
    void comparisons() {
        assertTrue(Money.rupees(2).isGreaterThan(Money.rupees(1)));
        assertFalse(Money.rupees(1).isGreaterThan(Money.rupees(1)));
        assertTrue(Money.rupees(1).isLessThan(Money.rupees(2)));
    }

    @Test
    void toStringUsesRupeeSymbolAndSeparators() {
        assertEquals("₹1,234.50", Money.ofPaise(123_450).toString());
        assertEquals("₹0.05", Money.ofPaise(5).toString());
        assertEquals("₹1,234,567.00", Money.rupees(1_234_567).toString());
    }

    @Test
    void equalAmountsAreEqual() {
        assertEquals(Money.rupees(5), Money.ofPaise(500));
    }
}
