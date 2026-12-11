package com.amalitech.hub;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class NewBookingTest {

    @Test
    void constructor_Throws_WhenHourNotWhole() {
        LocalDateTime halfPast = LocalDateTime.of(2025, 3, 3, 10, 30);

        assertThrows(IllegalArgumentException.class, () -> new NewBooking(1, 1, halfPast));
    }

    @Test
    void constructor_Throws_WhenHourMissing() {
        assertThrows(IllegalArgumentException.class, () -> new NewBooking(1, 1, null));
    }

    @Test
    void constructor_Throws_WhenMemberIdBelowOne() {
        LocalDateTime hour = LocalDateTime.of(2025, 3, 3, 10, 0);

        assertThrows(IllegalArgumentException.class, () -> new NewBooking(0, 1, hour));
    }

    @Test
    void constructor_Throws_WhenResourceIdBelowOne() {
        LocalDateTime hour = LocalDateTime.of(2025, 3, 3, 10, 0);

        assertThrows(IllegalArgumentException.class, () -> new NewBooking(1, 0, hour));
    }
}
