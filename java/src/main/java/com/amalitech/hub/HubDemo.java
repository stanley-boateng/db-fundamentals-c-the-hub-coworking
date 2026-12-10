package com.amalitech.hub;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import javax.sql.DataSource;

/**
 * Runs the data-access layer against the seeded database: create, read, update and delete for
 * a member and a booking, then a retry of export booking #45, which the schema refuses.
 * Output names records by ID only.
 */
public final class HubDemo {

    private static final String DATABASE_URL_VARIABLE = "HUB_DB_URL";
    private static final String DEMO_STAFF = "Hub Manager";
    private static final String DEMO_EMAIL = "demo.member@example.com";
    private static final String BOOKING_45_MEMBER_EMAIL = "zainab@sahelfoods.com";
    private static final LocalDateTime DEMO_HOUR = LocalDateTime.of(2025, 3, 3, 10, 0);
    private static final LocalDateTime BOOKING_45_HOUR = LocalDateTime.of(2025, 2, 20, 11, 0);
    private static final String STAFF_ID_BY_NAME =
            "SELECT staff_id FROM staff WHERE full_name = ?";
    private static final String RESOURCE_ID_BY_NAME =
            "SELECT resource_id FROM resource WHERE name = ?";

    private final MemberRepository members;
    private final BookingRepository bookings;

    HubDemo(MemberRepository members, BookingRepository bookings) {
        this.members = members;
        this.bookings = bookings;
    }

    public static void main(String[] args) {
        DataSource dataSource = EnvironmentDataSource.create(DATABASE_URL_VARIABLE);
        int staffId = idByName(dataSource, STAFF_ID_BY_NAME, DEMO_STAFF);
        ConnectionSource connections = new StaffConnectionSource(dataSource, staffId);
        HubDemo demo = new HubDemo(
                new JdbcMemberRepository(connections), new JdbcBookingRepository(connections));
        demo.showMemberLifecycle();
        demo.showBookingLifecycle(idByName(dataSource, RESOURCE_ID_BY_NAME, "Room B"));
        demo.showBooking45Refused(idByName(dataSource, RESOURCE_ID_BY_NAME, "Room A"));
    }

    private void showMemberLifecycle() {
        int memberId = members.create(new NewMember(null, "Demo Member", DEMO_EMAIL)).memberId();
        System.out.println("Created member " + memberId);
        try {
            System.out.println("Read member " + memberId + ", found: "
                    + members.findById(memberId).isPresent());
            members.update(new Member(memberId, null, "Demo Member Renamed", DEMO_EMAIL));
            System.out.println("Updated member " + memberId);
        } finally {
            members.delete(memberId);
            System.out.println("Deleted member " + memberId + ", still present: "
                    + members.findById(memberId).isPresent());
        }
    }

    private void showBookingLifecycle(int roomBId) {
        int bookerId = members.create(new NewMember(null, "Demo Member", DEMO_EMAIL)).memberId();
        try {
            showBookingSteps(bookerId, roomBId);
        } finally {
            members.delete(bookerId);
        }
    }

    private void showBookingSteps(int bookerId, int roomBId) {
        int bookingId = bookings.create(new NewBooking(bookerId, roomBId, DEMO_HOUR)).bookingId();
        System.out.println("Created booking " + bookingId + " for resource " + roomBId
                + " at " + DEMO_HOUR);
        try {
            System.out.println("Read booking " + bookingId + ", found: "
                    + bookings.findById(bookingId).isPresent());
            LocalDateTime nextHour = DEMO_HOUR.plusHours(1);
            bookings.update(new Booking(bookingId, bookerId, roomBId, nextHour));
            System.out.println("Moved booking " + bookingId + " to " + nextHour);
        } finally {
            bookings.delete(bookingId);
            System.out.println("Deleted booking " + bookingId + ", still present: "
                    + bookings.findById(bookingId).isPresent());
        }
    }

    private void showBooking45Refused(int roomAId) {
        Member booker = members.findByEmail(BOOKING_45_MEMBER_EMAIL).orElseThrow(
                () -> new IllegalStateException("Seed data missing: run sql/02_seed.sql first"));
        try {
            bookings.create(new NewBooking(booker.memberId(), roomAId, BOOKING_45_HOUR));
        } catch (DoubleBookingException e) {
            System.out.println("Export booking #45 refused: " + e.getMessage());
            return;
        }
        throw new IllegalStateException("Export booking #45 was accepted: Room A is double booked");
    }

    private static int idByName(DataSource dataSource, String sql, String name) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, name);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) {
                    throw new IllegalStateException(name + " not found: run sql/02_seed.sql first");
                }
                return rows.getInt(1);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not look up " + name, e);
        }
    }
}
