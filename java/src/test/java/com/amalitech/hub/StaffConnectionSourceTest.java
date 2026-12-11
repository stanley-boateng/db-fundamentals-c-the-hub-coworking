package com.amalitech.hub;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;

class StaffConnectionSourceTest {

    private static final int ANY_STAFF_ID = 1;

    @Test
    void constructor_Throws_WhenStaffIdNotPositive() {
        assertThrows(IllegalArgumentException.class,
                () -> new StaffConnectionSource(new PGSimpleDataSource(), 0));
    }

    @Test
    void open_ClosesConnectionAndRethrows_WhenStaffIdCannotBeSet() {
        SQLException statementFailure = new SQLException("Statement refused");
        StatementFailingConnection connection =
                StatementFailingConnection.closingNormally(statementFailure);
        StaffConnectionSource sut =
                new StaffConnectionSource(connection.dataSource(), ANY_STAFF_ID);

        SQLException result = assertThrows(SQLException.class, sut::open);

        assertAll(
                () -> assertSame(statementFailure, result),
                () -> assertTrue(connection.wasClosed()));
    }

    @Test
    void open_KeepsCloseFailureAsSuppressed_WhenCloseAlsoFails() {
        SQLException statementFailure = new SQLException("Statement refused");
        SQLException closeFailure = new SQLException("Close refused");
        StatementFailingConnection connection =
                StatementFailingConnection.failingToClose(statementFailure, closeFailure);
        StaffConnectionSource sut =
                new StaffConnectionSource(connection.dataSource(), ANY_STAFF_ID);

        SQLException result = assertThrows(SQLException.class, sut::open);

        assertArrayEquals(new Throwable[] {closeFailure}, result.getSuppressed());
    }
}
