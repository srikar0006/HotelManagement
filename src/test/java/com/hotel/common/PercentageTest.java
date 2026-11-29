package com.hotel.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests that a Percentage is always between 0 and 100. */
class PercentageTest {

    @Test
    void outOfRangePercentagesCannotBeCreated() {
        assertThrows(DomainException.class, () -> Percentage.of(-1));
        assertThrows(DomainException.class, () -> Percentage.of(101));
    }

    @Test
    void boundariesAreAllowed() {
        assertEquals(0, Percentage.of(0).value());
        assertEquals(100, Percentage.of(100).value());
    }

    @Test
    void appliesToMoney() {
        assertEquals(Money.rupees(375), Percentage.of(15).of(Money.rupees(2500)));
    }

    @Test
    void comparesByValue() {
        assertTrue(Percentage.of(15).isGreaterThan(Percentage.of(10)));
    }
}
