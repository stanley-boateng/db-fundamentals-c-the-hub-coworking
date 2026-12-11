package com.amalitech.hub;

import java.time.LocalDateTime;
import javax.sql.DataSource;

/**
 * Runs the data-access layer against the seeded database: create, read, update and delete for
 * a member and a booking, then a booking of the hour that export booking #45 wanted, which the
 * schema refuses. Output names records by ID only.
 */
public final class HubDemo {

    private static final String DATABASE_URL_VARIABLE = "HUB_DB_URL";
    private static final String DEMO_STAFF = "Hub Manager";
    private static final String DEMO_EMAIL = "demo.member@example.com";
    private static final String DEMO_ROOM = "Room B";
    private static final String BOOKING_45_ROOM = "Room A";
    private static final LocalDateTime DEMO_HOUR = LocalDateTime.of(2025, 3, 3, 10, 0);
    private static final LocalDateTime BOOKING_45_HOUR = LocalDateTime.of(2025, 2, 20, 11, 0);

    private final MemberRepository members;
    private final BookingRepository bookings;

    HubDemo(MemberRepository members, BookingRepository bookings) {
        this.members = members;
        this.bookings = bookings;
    }

    public static void main(String[] args) {
        DataSource dataSource = EnvironmentDataSource.create(DATABASE_URL_VARIABLE);
        JdbcIdLookup ids = new JdbcIdLookup(dataSource::getConnection);
        ConnectionSource connections =
                new StaffConnectionSource(dataSource, ids.staffId(DEMO_STAFF));
        HubDemo demo = new HubDemo(
                new JdbcMemberRepository(connections), new JdbcBookingRepository(connections));
        demo.showMemberLifecycle();
        demo.showBookings(ids.resourceId(DEMO_ROOM), ids.resourceId(BOOKING_45_ROOM));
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

    private void showBookings(int demoRoomId, int booking45RoomId) {
        int bookerId = members.create(new NewMember(null, "Demo Member", DEMO_EMAIL)).memberId();
        try {
            showBookingLifecycle(bookerId, demoRoomId);
            showBooking45Refused(bookerId, booking45RoomId);
        } finally {
            members.delete(bookerId);
        }
    }

    private void showBookingLifecycle(int bookerId, int roomId) {
        int bookingId = bookings.create(new NewBooking(bookerId, roomId, DEMO_HOUR)).bookingId();
        System.out.println("Created booking " + bookingId + " for resource " + roomId
                + " at " + DEMO_HOUR);
        try {
            System.out.println("Read booking " + bookingId + ", found: "
                    + bookings.findById(bookingId).isPresent());
            LocalDateTime nextHour = DEMO_HOUR.plusHours(1);
            bookings.update(new Booking(bookingId, bookerId, roomId, nextHour));
            System.out.println("Moved booking " + bookingId + " to " + nextHour);
        } finally {
            bookings.delete(bookingId);
            System.out.println("Deleted booking " + bookingId + ", still present: "
                    + bookings.findById(bookingId).isPresent());
        }
    }

    // Booking #45 was a second booking of an hour that #44 already held. Who made it does not
    // matter to the rule, so the demo member tries the same room and hour.
    private void showBooking45Refused(int bookerId, int roomId) {
        Booking accepted;
        try {
            accepted = bookings.create(new NewBooking(bookerId, roomId, BOOKING_45_HOUR));
        } catch (DoubleBookingException e) {
            System.out.println("Booking of export #45's hour refused: " + e.getMessage());
            return;
        }
        bookings.delete(accepted.bookingId());
        throw new IllegalStateException("Booking of export #45's hour was accepted: "
                + "resource " + roomId + " would be double booked");
    }
}
