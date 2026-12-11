package com.amalitech.hub;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class BookingTest {

    private static final LocalDateTime HOUR = LocalDateTime.of(2025, 3, 3, 10, 0);

    @Test
    void constructor_Throws_WhenBookingIdBelowOne() {
        assertThrows(IllegalArgumentException.class, () -> new Booking(0, 1, 1, HOUR));
    }

    @Test
    void constructor_Throws_WhenMemberIdBelowOne() {
        assertThrows(IllegalArgumentException.class, () -> new Booking(1, 0, 1, HOUR));
    }

    @Test
    void constructor_Throws_WhenResourceIdBelowOne() {
        assertThrows(IllegalArgumentException.class, () -> new Booking(1, 1, 0, HOUR));
    }

    @Test
    void constructor_Throws_WhenHourNotWhole() {
        LocalDateTime halfPast = HOUR.plusMinutes(30);

        assertThrows(IllegalArgumentException.class, () -> new Booking(1, 1, 1, halfPast));
    }
}
