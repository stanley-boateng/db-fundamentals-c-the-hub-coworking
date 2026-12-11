package com.amalitech.hub;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;

/** Booking storage in PostgreSQL over plain JDBC, using parameterised statements only. */
public final class JdbcBookingRepository implements BookingRepository {

    private static final String UNIQUE_VIOLATION = "23505";
    private static final String ONE_BOOKING_PER_RESOURCE_HOUR = "booking_one_per_resource_hour";
    private static final String INSERT_BOOKING = """
            INSERT INTO booking (member_id, resource_id, hour_starting)
            VALUES (?, ?, ?)
            RETURNING booking_id, member_id, resource_id, hour_starting""";
    private static final String SELECT_BY_ID = """
            SELECT booking_id, member_id, resource_id, hour_starting
            FROM booking
            WHERE booking_id = ?""";
    private static final String SELECT_ALL = """
            SELECT booking_id, member_id, resource_id, hour_starting
            FROM booking
            ORDER BY booking_id""";
    private static final String UPDATE_BOOKING = """
            UPDATE booking
            SET member_id = ?, resource_id = ?, hour_starting = ?
            WHERE booking_id = ?""";
    private static final String DELETE_BOOKING = "DELETE FROM booking WHERE booking_id = ?";

    private final ConnectionSource connections;

    public JdbcBookingRepository(ConnectionSource connections) {
        this.connections = Objects.requireNonNull(connections, "connections");
    }

    @Override
    public Booking create(NewBooking newBooking) {
        Objects.requireNonNull(newBooking, "newBooking");
        try (Connection connection = connections.open();
             PreparedStatement statement = connection.prepareStatement(INSERT_BOOKING)) {
            statement.setInt(1, newBooking.memberId());
            statement.setInt(2, newBooking.resourceId());
            statement.setObject(3, newBooking.hourStarting());
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) {
                    throw new DataAccessException("Insert returned no row");
                }
                return toBooking(rows);
            }
        } catch (SQLException e) {
            if (isDoubleBooking(e)) {
                throw new DoubleBookingException(
                        newBooking.resourceId(), newBooking.hourStarting(), e);
            }
            throw new DataAccessException("Could not create booking", e);
        }
    }

    @Override
    public Optional<Booking> findById(int bookingId) {
        try (Connection connection = connections.open();
             PreparedStatement statement = connection.prepareStatement(SELECT_BY_ID)) {
            statement.setInt(1, bookingId);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(toBooking(rows)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read booking " + bookingId, e);
        }
    }

    @Override
    public List<Booking> findAll() {
        try (Connection connection = connections.open();
             PreparedStatement statement = connection.prepareStatement(SELECT_ALL);
             ResultSet rows = statement.executeQuery()) {
            List<Booking> bookings = new ArrayList<>();
            while (rows.next()) {
                bookings.add(toBooking(rows));
            }
            return List.copyOf(bookings);
        } catch (SQLException e) {
            throw new DataAccessException("Could not read bookings", e);
        }
    }

    @Override
    public void update(Booking booking) {
        Objects.requireNonNull(booking, "booking");
        try (Connection connection = connections.open();
             PreparedStatement statement = connection.prepareStatement(UPDATE_BOOKING)) {
            statement.setInt(1, booking.memberId());
            statement.setInt(2, booking.resourceId());
            statement.setObject(3, booking.hourStarting());
            statement.setInt(4, booking.bookingId());
            requireOneRowChanged(statement.executeUpdate(), booking.bookingId());
        } catch (SQLException e) {
            if (isDoubleBooking(e)) {
                throw new DoubleBookingException(booking.resourceId(), booking.hourStarting(), e);
            }
            throw new DataAccessException("Could not update booking " + booking.bookingId(), e);
        }
    }

    @Override
    public void delete(int bookingId) {
        try (Connection connection = connections.open();
             PreparedStatement statement = connection.prepareStatement(DELETE_BOOKING)) {
            statement.setInt(1, bookingId);
            requireOneRowChanged(statement.executeUpdate(), bookingId);
        } catch (SQLException e) {
            throw new DataAccessException("Could not delete booking " + bookingId, e);
        }
    }

    private static boolean isDoubleBooking(SQLException failure) {
        if (!(failure instanceof PSQLException postgresFailure)
                || !UNIQUE_VIOLATION.equals(postgresFailure.getSQLState())) {
            return false;
        }
        ServerErrorMessage details = postgresFailure.getServerErrorMessage();
        return details != null && ONE_BOOKING_PER_RESOURCE_HOUR.equals(details.getConstraint());
    }

    private static void requireOneRowChanged(int changedRows, int bookingId) {
        if (changedRows == 0) {
            throw new RecordNotFoundException("No booking with id " + bookingId);
        }
    }

    private static Booking toBooking(ResultSet rows) throws SQLException {
        return new Booking(
                rows.getInt("booking_id"),
                rows.getInt("member_id"),
                rows.getInt("resource_id"),
                rows.getObject("hour_starting", LocalDateTime.class));
    }
}
