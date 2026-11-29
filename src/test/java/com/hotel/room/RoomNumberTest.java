package com.hotel.room;

import com.hotel.common.DomainException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Tests RoomNumber: exactly 3 digits, first digit is the floor 1-9. */
class RoomNumberTest {

    @ParameterizedTest
    @ValueSource(ints = {0, 7, 42, 99, 1000, -101})
    void numbersWithoutThreeDigitsAreRejected(int value) {
        assertThrows(DomainException.class, () -> RoomNumber.of(value));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "12", "1234", "01A", "abc", "012"})
    void badTextIsRejected(String text) {
        assertThrows(DomainException.class, () -> RoomNumber.parse(text));
    }

    @Test
    void nullTextIsRejected() {
        assertThrows(DomainException.class, () -> RoomNumber.parse(null));
    }

    @Test
    void floorIsFirstDigit() {
        assertEquals(1, RoomNumber.of(101).floor());
        assertEquals(9, RoomNumber.of(999).floor());
        assertEquals(2, RoomNumber.parse("204").floor());
    }

    @Test
    void sameNumberIsEqual() {
        assertEquals(RoomNumber.of(305), RoomNumber.parse("305"));
    }
}
