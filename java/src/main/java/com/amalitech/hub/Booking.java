package com.amalitech.hub;

import java.time.LocalDateTime;

/** A stored booking of one room or desk for one whole hour. */
public record Booking(int bookingId, int memberId, int resourceId, LocalDateTime hourStarting) {

    public Booking {
        Require.positive(bookingId, "bookingId");
        Require.positive(memberId, "memberId");
        Require.positive(resourceId, "resourceId");
        Require.wholeHour(hourStarting, "hourStarting");
    }
}
