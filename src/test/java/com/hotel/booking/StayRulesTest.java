package com.hotel.booking;

import com.hotel.common.DomainException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Tests StayRules: 1-30 nights, not in the past, at most 365 days ahead. "Today" is fixed by TestData. */
class StayRulesTest {

    private final StayRules rules = new StayRules(TestData.CLOCK);

    @Test
    void oneNightTodayIsAllowed() {
        assertDoesNotThrow(() -> rules.check(TestData.stay(0, 1)));
    }

    @Test
    void thirtyNightsIsAllowedButThirtyOneIsNot() {
        assertDoesNotThrow(() -> rules.check(TestData.stay(1, 30)));
        assertThrows(DomainException.class, () -> rules.check(TestData.stay(1, 31)));
    }

    @Test
    void checkInYesterdayIsRejected() {
        assertThrows(DomainException.class, () -> rules.check(TestData.stay(-1, 2)));
    }

    @Test
    void exactly365DaysAheadIsAllowedButNot366() {
        assertDoesNotThrow(() -> rules.check(TestData.stay(365, 1)));
        assertThrows(DomainException.class, () -> rules.check(TestData.stay(366, 1)));
    }
}
