package com.amalitech.hub;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.amalitech.hub.TestDatabase.AuditEntry;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@RequiresTestDatabase
class JdbcBookingRepositoryTest {

    private static final int UNKNOWN_ID = 999;
    private static final LocalDateTime HOUR = LocalDateTime.of(2025, 3, 3, 10, 0);
    private static final LocalDateTime NEXT_HOUR = HOUR.plusHours(1);

    @BeforeEach
    void rebuildDatabase() {
        TestDatabase.rebuild();
    }

    @Test
    void create_ReturnsBookingWithGeneratedIdAndGivenDetails() {
        JdbcBookingRepository sut = newRepository();
        int memberId = TestDatabase.insertMember("Member One", "one@example.com");
        int roomId = TestDatabase.insertResource("Room B", "ROOM");

        Booking result = sut.create(new NewBooking(memberId, roomId, HOUR));

        assertAll(
                () -> assertTrue(result.bookingId() > 0),
                () -> assertEquals(memberId, result.memberId()),
                () -> assertEquals(roomId, result.resourceId()),
                () -> assertEquals(HOUR, result.hourStarting()));
    }

    @Test
    void findById_ReturnsCreatedBooking() {
        JdbcBookingRepository sut = newRepository();
        int memberId = TestDatabase.insertMember("Member One", "one@example.com");
        int roomId = TestDatabase.insertResource("Room B", "ROOM");
        Booking created = sut.create(new NewBooking(memberId, roomId, HOUR));

        Optional<Booking> result = sut.findById(created.bookingId());

        assertEquals(Optional.of(created), result);
    }

    @Test
    void findById_ReturnsEmpty_WhenIdUnknown() {
        JdbcBookingRepository sut = newRepository();

        Optional<Booking> result = sut.findById(UNKNOWN_ID);

        assertEquals(Optional.empty(), result);
    }

    @Test
    void findAll_ReturnsEveryBookingInIdOrder() {
        JdbcBookingRepository sut = newRepository();
        int memberId = TestDatabase.insertMember("Member One", "one@example.com");
        int roomId = TestDatabase.insertResource("Room B", "ROOM");
        Booking first = sut.create(new NewBooking(memberId, roomId, HOUR));
        Booking second = sut.create(new NewBooking(memberId, roomId, NEXT_HOUR));

        List<Booking> result = sut.findAll();

        assertEquals(List.of(first, second), result);
    }

    @Test
    void update_ChangesStoredDetails() {
        JdbcBookingRepository sut = newRepository();
        int memberId = TestDatabase.insertMember("Member One", "one@example.com");
        int roomId = TestDatabase.insertResource("Room B", "ROOM");
        Booking created = sut.create(new NewBooking(memberId, roomId, HOUR));
        Booking changed = new Booking(created.bookingId(), memberId, roomId, NEXT_HOUR);

        sut.update(changed);

        assertEquals(Optional.of(changed), sut.findById(created.bookingId()));
    }

    @Test
    void update_Throws_WhenIdUnknown() {
        JdbcBookingRepository sut = newRepository();
        int memberId = TestDatabase.insertMember("Member One", "one@example.com");
        int roomId = TestDatabase.insertResource("Room B", "ROOM");
        Booking unknown = new Booking(UNKNOWN_ID, memberId, roomId, HOUR);

        assertThrows(RecordNotFoundException.class, () -> sut.update(unknown));
    }

    @Test
    void update_ThrowsDoubleBooking_WhenMovedIntoTakenHour() {
        JdbcBookingRepository sut = newRepository();
        int memberId = TestDatabase.insertMember("Member One", "one@example.com");
        int roomId = TestDatabase.insertResource("Room B", "ROOM");
        sut.create(new NewBooking(memberId, roomId, HOUR));
        Booking later = sut.create(new NewBooking(memberId, roomId, NEXT_HOUR));
        Booking moved = new Booking(later.bookingId(), memberId, roomId, HOUR);

        assertThrows(DoubleBookingException.class, () -> sut.update(moved));
    }

    @Test
    void delete_RemovesBooking() {
        JdbcBookingRepository sut = newRepository();
        int memberId = TestDatabase.insertMember("Member One", "one@example.com");
        int roomId = TestDatabase.insertResource("Room B", "ROOM");
        Booking created = sut.create(new NewBooking(memberId, roomId, HOUR));

        sut.delete(created.bookingId());

        assertEquals(Optional.empty(), sut.findById(created.bookingId()));
    }

    @Test
    void delete_Throws_WhenIdUnknown() {
        JdbcBookingRepository sut = newRepository();

        assertThrows(RecordNotFoundException.class, () -> sut.delete(UNKNOWN_ID));
    }

    @Test
    void create_ThrowsDoubleBooking_WhenRoomTakenForThatHour() {
        JdbcBookingRepository sut = newRepository();
        int firstMemberId = TestDatabase.insertMember("Member One", "one@example.com");
        int secondMemberId = TestDatabase.insertMember("Member Two", "two@example.com");
        int roomId = TestDatabase.insertResource("Room A", "ROOM");
        sut.create(new NewBooking(firstMemberId, roomId, HOUR));
        NewBooking clash = new NewBooking(secondMemberId, roomId, HOUR);

        assertThrows(DoubleBookingException.class, () -> sut.create(clash));
    }

    @Test
    void create_ThrowsDoubleBooking_WhenDeskTakenForThatHour() {
        JdbcBookingRepository sut = newRepository();
        int firstMemberId = TestDatabase.insertMember("Member One", "one@example.com");
        int secondMemberId = TestDatabase.insertMember("Member Two", "two@example.com");
        int deskId = TestDatabase.insertResource("Desk 1", "DESK");
        sut.create(new NewBooking(firstMemberId, deskId, HOUR));
        NewBooking clash = new NewBooking(secondMemberId, deskId, HOUR);

        assertThrows(DoubleBookingException.class, () -> sut.create(clash));
    }

    @Test
    void create_Succeeds_WhenSameHourIsInDifferentRoom() {
        JdbcBookingRepository sut = newRepository();
        int firstMemberId = TestDatabase.insertMember("Member One", "one@example.com");
        int secondMemberId = TestDatabase.insertMember("Member Two", "two@example.com");
        int roomAId = TestDatabase.insertResource("Room A", "ROOM");
        int roomBId = TestDatabase.insertResource("Room B", "ROOM");
        sut.create(new NewBooking(firstMemberId, roomAId, HOUR));

        Booking result = sut.create(new NewBooking(secondMemberId, roomBId, HOUR));

        assertEquals(roomBId, result.resourceId());
    }

    @Test
    void create_ThrowsPlainDataAccessException_WhenMemberUnknown() {
        JdbcBookingRepository sut = newRepository();
        int roomId = TestDatabase.insertResource("Room B", "ROOM");
        NewBooking orphan = new NewBooking(UNKNOWN_ID, roomId, HOUR);

        DataAccessException result = assertThrows(DataAccessException.class,
                () -> sut.create(orphan));

        assertEquals(DataAccessException.class, result.getClass());
    }

    @Test
    void everyChange_IsAuditedUnderConfiguredStaff() {
        TestDatabase.insertStaff("Other Staff");
        int staffId = TestDatabase.insertStaff("Test Staff");
        JdbcBookingRepository sut = new JdbcBookingRepository(
                new StaffConnectionSource(TestDatabase.dataSource(), staffId));
        int memberId = TestDatabase.insertMember("Member One", "one@example.com");
        int roomId = TestDatabase.insertResource("Room B", "ROOM");

        Booking created = sut.create(new NewBooking(memberId, roomId, HOUR));
        sut.update(new Booking(created.bookingId(), memberId, roomId, NEXT_HOUR));
        sut.delete(created.bookingId());

        List<AuditEntry> result = TestDatabase.auditTrail("booking", created.bookingId());
        assertEquals(List.of(
                new AuditEntry("INSERT", staffId),
                new AuditEntry("UPDATE", staffId),
                new AuditEntry("DELETE", staffId)), result);
    }

    private static JdbcBookingRepository newRepository() {
        int staffId = TestDatabase.insertStaff("Test Staff");
        return new JdbcBookingRepository(
                new StaffConnectionSource(TestDatabase.dataSource(), staffId));
    }
}
