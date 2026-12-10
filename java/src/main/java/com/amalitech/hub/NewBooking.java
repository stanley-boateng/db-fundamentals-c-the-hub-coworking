package com.amalitech.hub;

import java.time.LocalDateTime;

/** A booking not yet stored: one member, one room or desk, one whole hour. */
public record NewBooking(int memberId, int resourceId, LocalDateTime hourStarting) {

    public NewBooking {
        Require.positive(memberId, "memberId");
        Require.positive(resourceId, "resourceId");
        Require.wholeHour(hourStarting, "hourStarting");
    }
}
