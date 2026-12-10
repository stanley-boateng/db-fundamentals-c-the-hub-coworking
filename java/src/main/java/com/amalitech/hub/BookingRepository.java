package com.amalitech.hub;

import java.util.List;
import java.util.Optional;

/** Stores and retrieves bookings. */
public interface BookingRepository {

    /** @throws DoubleBookingException if the room or desk is already booked for that hour */
    Booking create(NewBooking newBooking);

    Optional<Booking> findById(int bookingId);

    /** Returns every booking in ID order. */
    List<Booking> findAll();

    /**
     * @throws DoubleBookingException if the room or desk is already booked for that hour
     * @throws RecordNotFoundException if no booking has the given ID
     */
    void update(Booking booking);

    /** @throws RecordNotFoundException if no booking has the given ID */
    void delete(int bookingId);
}
