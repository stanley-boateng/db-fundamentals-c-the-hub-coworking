package com.amalitech.hub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class StaffConnectionSourceTest {

    @BeforeEach
    void rebuildDatabase() {
        TestDatabase.rebuild();
    }

    @Test
    void staffIdIsSet_OnOpen() throws SQLException {
        int staffId = TestDatabase.insertStaff("Test Staff");
        StaffConnectionSource sut = new StaffConnectionSource(TestDatabase.dataSource(), staffId);

        String result;
        try (Connection connection = sut.open();
             Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("SELECT current_setting('hub.staff_id')")) {
            rows.next();
            result = rows.getString(1);
        }

        assertEquals(String.valueOf(staffId), result);
    }

    @Test
    void staffIdIsRejected_WhenNotPositive() {
        assertThrows(IllegalArgumentException.class,
                () -> new StaffConnectionSource(TestDatabase.dataSource(), 0));
    }
}
