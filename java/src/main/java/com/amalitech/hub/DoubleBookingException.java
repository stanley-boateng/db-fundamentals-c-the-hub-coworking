package com.amalitech.hub;

import java.time.LocalDateTime;

/** The room or desk is already booked for that hour. */
public class DoubleBookingException extends DataAccessException {
    private static final long serialVersionUID = 1L;

    public DoubleBookingException(int resourceId, LocalDateTime hourStarting, Throwable cause) {
        super("Resource " + resourceId + " is already booked for the hour starting "
                + hourStarting, cause);
    }
}
