package com.amalitech.hub;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

class RepositoryArgumentTest {

    @Test
    void createAndUpdate_ThrowWithoutOpeningConnection_WhenMemberMissing() {
        JdbcMemberRepository sut = new JdbcMemberRepository(neverOpened());

        assertAll(
                () -> assertRejectedAsMissing("newMember", () -> sut.create(null)),
                () -> assertRejectedAsMissing("member", () -> sut.update(null)));
    }

    @Test
    void createAndUpdate_ThrowWithoutOpeningConnection_WhenBookingMissing() {
        JdbcBookingRepository sut = new JdbcBookingRepository(neverOpened());

        assertAll(
                () -> assertRejectedAsMissing("newBooking", () -> sut.create(null)),
                () -> assertRejectedAsMissing("booking", () -> sut.update(null)));
    }

    @Test
    void createMember_Throws_WhenInsertReturnsNoRow() {
        JdbcMemberRepository sut = new JdbcMemberRepository(NoRowsReturned.connections());
        NewMember newMember = new NewMember(null, "Any Name", "any@example.com");

        assertReportedAsMissingRow(() -> sut.create(newMember));
    }

    @Test
    void createBooking_Throws_WhenInsertReturnsNoRow() {
        JdbcBookingRepository sut = new JdbcBookingRepository(NoRowsReturned.connections());
        NewBooking newBooking = new NewBooking(1, 1, LocalDateTime.of(2025, 3, 3, 10, 0));

        assertReportedAsMissingRow(() -> sut.create(newBooking));
    }

    @Test
    void lookups_ThrowWithoutOpeningConnection_WhenNameBlank() {
        JdbcIdLookup sut = new JdbcIdLookup(neverOpened());

        assertAll(
                () -> assertThrows(IllegalArgumentException.class, () -> sut.staffId(" ")),
                () -> assertThrows(IllegalArgumentException.class, () -> sut.resourceId(null)));
    }

    private static ConnectionSource neverOpened() {
        return () -> fail("A connection was opened for an invalid argument");
    }

    private static void assertRejectedAsMissing(String argument, Executable operation) {
        NullPointerException result = assertThrows(NullPointerException.class, operation);
        assertEquals(argument, result.getMessage());
    }

    private static void assertReportedAsMissingRow(Executable operation) {
        DataAccessException result = assertThrows(DataAccessException.class, operation);
        assertAll(
                () -> assertEquals("Insert returned no row", result.getMessage()),
                () -> assertNull(result.getCause()));
    }
}
