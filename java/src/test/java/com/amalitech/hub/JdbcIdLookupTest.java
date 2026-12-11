package com.amalitech.hub;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@RequiresTestDatabase
class JdbcIdLookupTest {

    @BeforeEach
    void rebuildDatabase() {
        TestDatabase.rebuild();
    }

    @Test
    void staffId_ReturnsIdOfOnlyStaffMemberWithName() {
        TestDatabase.insertStaff("Other Staff");
        int staffId = TestDatabase.insertStaff("Hub Manager");
        JdbcIdLookup sut = newLookup();

        int result = sut.staffId("Hub Manager");

        assertEquals(staffId, result);
    }

    @Test
    void staffId_ThrowsNotFound_WhenNoStaffMemberHasName() {
        JdbcIdLookup sut = newLookup();

        assertThrows(RecordNotFoundException.class, () -> sut.staffId("Hub Manager"));
    }

    @Test
    void staffId_Throws_WhenSeveralStaffMembersShareName() {
        TestDatabase.insertStaff("Hub Manager");
        TestDatabase.insertStaff("Hub Manager");
        JdbcIdLookup sut = newLookup();

        DataAccessException result =
                assertThrows(DataAccessException.class, () -> sut.staffId("Hub Manager"));

        assertAll(
                () -> assertEquals(DataAccessException.class, result.getClass()),
                () -> assertFalse(result.getMessage().contains("Hub Manager")));
    }

    @Test
    void resourceId_ReturnsIdOfNamedResource() {
        TestDatabase.insertResource("Room A", "ROOM");
        int roomBId = TestDatabase.insertResource("Room B", "ROOM");
        JdbcIdLookup sut = newLookup();

        int result = sut.resourceId("Room B");

        assertEquals(roomBId, result);
    }

    private static JdbcIdLookup newLookup() {
        return new JdbcIdLookup(TestDatabase.dataSource()::getConnection);
    }
}
