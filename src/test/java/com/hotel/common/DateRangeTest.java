package com.hotel.common;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests DateRange: checkout after checkin, night listing and overlap rules. */
class DateRangeTest {

    private static final LocalDate JAN_1 = LocalDate.of(2027, 1, 1);
    private static final LocalDate JAN_2 = LocalDate.of(2027, 1, 2);
    private static final LocalDate JAN_3 = LocalDate.of(2027, 1, 3);
    private static final LocalDate JAN_5 = LocalDate.of(2027, 1, 5);

    @Test
    void checkoutBeforeCheckinIsRejected() {
        assertThrows(DomainException.class, () -> DateRange.of(JAN_3, JAN_1));
    }

    @Test
    void sameDayCheckoutIsRejected() {
        assertThrows(DomainException.class, () -> DateRange.of(JAN_1, JAN_1));
    }

    @Test
    void nullDatesAreRejected() {
        assertThrows(DomainException.class, () -> DateRange.of(null, JAN_1));
        assertThrows(DomainException.class, () -> DateRange.of(JAN_1, null));
    }

    @Test
    void nightsListsEachNightButNotCheckoutDay() {
        DateRange stay = DateRange.of(JAN_1, JAN_3);
        assertEquals(List.of(JAN_1, JAN_2), stay.nights());
        assertEquals(2, stay.numberOfNights());
    }

    @Test
    void overlappingStaysOverlap() {
        assertTrue(DateRange.of(JAN_1, JAN_3).overlaps(DateRange.of(JAN_2, JAN_5)));
        assertTrue(DateRange.of(JAN_2, JAN_5).overlaps(DateRange.of(JAN_1, JAN_3)));
    }

    @Test
    void stayInsideAnotherOverlaps() {
        assertTrue(DateRange.of(JAN_1, JAN_5).overlaps(DateRange.of(JAN_2, JAN_3)));
    }

    @Test
    void backToBackStaysDoNotOverlap() {
        // One guest leaves on the 3rd, the next arrives on the 3rd: allowed.
        assertFalse(DateRange.of(JAN_1, JAN_3).overlaps(DateRange.of(JAN_3, JAN_5)));
    }

    @Test
    void containsNightExcludesCheckoutDay() {
        DateRange stay = DateRange.of(JAN_1, JAN_3);
        assertTrue(stay.containsNight(JAN_2));
        assertFalse(stay.containsNight(JAN_3));
    }

    @Test
    void datesAreShownAsDayMonthYear() {
        assertEquals("01/01/2027", DateRange.format(JAN_1));
        assertEquals("01/01/2027 to 03/01/2027 (2 nights)", DateRange.of(JAN_1, JAN_3).toString());
    }

    @Test
    void errorMessageUsesDayMonthYear() {
        DomainException e = assertThrows(DomainException.class, () -> DateRange.of(JAN_3, JAN_1));
        assertEquals("Check-out 01/01/2027 must be after check-in 03/01/2027", e.getMessage());
    }
}
