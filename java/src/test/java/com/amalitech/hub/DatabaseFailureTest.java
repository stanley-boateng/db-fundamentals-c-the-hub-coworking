package com.amalitech.hub;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.SQLException;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.postgresql.util.PSQLException;
import org.postgresql.util.PSQLState;
import org.postgresql.util.ServerErrorMessage;

class DatabaseFailureTest {

    private static final LocalDateTime HOUR = LocalDateTime.of(2025, 3, 3, 10, 0);
    private static final NewMember ANY_NEW_MEMBER =
            new NewMember(null, "Any Name", "any@example.com");
    private static final Member ANY_MEMBER = new Member(1, null, "Any Name", "any@example.com");
    private static final NewBooking ANY_NEW_BOOKING = new NewBooking(1, 1, HOUR);
    private static final Booking ANY_BOOKING = new Booking(1, 1, 1, HOUR);

    @Test
    void everyMemberOperation_ReportsFailureWithCause_WhenDatabaseUnreachable() {
        SQLException outage = new SQLException("Connection refused");
        JdbcMemberRepository sut = new JdbcMemberRepository(failingWith(outage));

        assertAll(
                () -> assertReportedWithCause(outage, () -> sut.create(ANY_NEW_MEMBER)),
                () -> assertReportedWithCause(outage, () -> sut.findById(1)),
                () -> assertReportedWithCause(outage, () -> sut.findByEmail("any@example.com")),
                () -> assertReportedWithCause(outage, sut::findAll),
                () -> assertReportedWithCause(outage, () -> sut.update(ANY_MEMBER)),
                () -> assertReportedWithCause(outage, () -> sut.delete(1)));
    }

    @Test
    void everyBookingOperation_ReportsFailureWithCause_WhenDatabaseUnreachable() {
        SQLException outage = new SQLException("Connection refused");
        JdbcBookingRepository sut = new JdbcBookingRepository(failingWith(outage));

        assertAll(
                () -> assertReportedWithCause(outage, () -> sut.create(ANY_NEW_BOOKING)),
                () -> assertReportedWithCause(outage, () -> sut.findById(1)),
                () -> assertReportedWithCause(outage, sut::findAll),
                () -> assertReportedWithCause(outage, () -> sut.update(ANY_BOOKING)),
                () -> assertReportedWithCause(outage, () -> sut.delete(1)));
    }

    @Test
    void everyLookup_ReportsFailureWithCause_WhenDatabaseUnreachable() {
        SQLException outage = new SQLException("Connection refused");
        JdbcIdLookup sut = new JdbcIdLookup(failingWith(outage));

        assertAll(
                () -> assertReportedWithCause(outage, () -> sut.staffId("Any Name")),
                () -> assertReportedWithCause(outage, () -> sut.resourceId("Any Room")));
    }

    @Test
    void create_ReportsPlainFailure_WhenAnotherUniqueConstraintIsViolated() {
        SQLException otherViolation = new PSQLException(new ServerErrorMessage(
                "SERROR\0C23505\0Mduplicate key value\0nsome_other_constraint\0"));
        JdbcBookingRepository sut = new JdbcBookingRepository(failingWith(otherViolation));

        assertReportedWithCause(otherViolation, () -> sut.create(ANY_NEW_BOOKING));
    }

    @Test
    void create_ReportsPlainFailure_WhenViolationHasNoServerDetails() {
        SQLException bareViolation =
                new PSQLException("duplicate key value", PSQLState.UNIQUE_VIOLATION);
        JdbcBookingRepository sut = new JdbcBookingRepository(failingWith(bareViolation));

        assertReportedWithCause(bareViolation, () -> sut.create(ANY_NEW_BOOKING));
    }

    private static ConnectionSource failingWith(SQLException failure) {
        return () -> {
            throw failure;
        };
    }

    private static void assertReportedWithCause(SQLException cause, Executable operation) {
        DataAccessException result = assertThrows(DataAccessException.class, operation);
        assertAll(
                () -> assertEquals(DataAccessException.class, result.getClass()),
                () -> assertSame(cause, result.getCause()));
    }
}
