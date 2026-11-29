package com.hotel.common;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests TimeWindow: end after start, start included, end excluded. */
class TimeWindowTest {

    private static final Instant NOON = Instant.parse("2027-01-01T12:00:00Z");

    @Test
    void endNotAfterStartIsRejected() {
        assertThrows(DomainException.class, () -> new TimeWindow(NOON, NOON));
        assertThrows(DomainException.class, () -> new TimeWindow(NOON, NOON.minusSeconds(1)));
    }

    @Test
    void startIsInsideEndIsNot() {
        TimeWindow tenMinutes = TimeWindow.startingAt(NOON, Duration.ofMinutes(10));
        assertTrue(tenMinutes.contains(NOON));
        assertTrue(tenMinutes.contains(NOON.plusSeconds(599)));
        assertFalse(tenMinutes.contains(NOON.plusSeconds(600)));
    }

    @Test
    void hasEndedExactlyAtEnd() {
        TimeWindow tenMinutes = TimeWindow.startingAt(NOON, Duration.ofMinutes(10));
        assertFalse(tenMinutes.hasEndedBy(NOON.plusSeconds(599)));
        assertTrue(tenMinutes.hasEndedBy(NOON.plusSeconds(600)));
    }
}
