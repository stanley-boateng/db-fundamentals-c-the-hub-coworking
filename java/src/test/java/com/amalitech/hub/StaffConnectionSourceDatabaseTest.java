package com.amalitech.hub;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.Test;

@RequiresTestDatabase
class StaffConnectionSourceDatabaseTest {

    @Test
    void open_SetsStaffIdForAuditTrigger() throws SQLException {
        TestDatabase.rebuild();
        TestDatabase.insertStaff("Other Staff");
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
}
