package com.amalitech.hub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class NewMemberTest {

    @Test
    void constructor_Throws_WhenNameBlank() {
        assertThrows(IllegalArgumentException.class,
                () -> new NewMember(null, " ", "ama@example.com"));
    }

    @Test
    void constructor_Throws_WhenEmailMissing() {
        assertThrows(IllegalArgumentException.class,
                () -> new NewMember(null, "Ama Mensah", null));
    }

    @Test
    void constructor_Throws_WhenCompanyIdBelowOne() {
        assertThrows(IllegalArgumentException.class,
                () -> new NewMember(0, "Ama Mensah", "ama@example.com"));
    }

    @Test
    void toString_LeavesOutNameAndEmail() {
        NewMember sut = new NewMember(3, "Ama Mensah", "ama@example.com");

        String result = sut.toString();

        assertEquals("NewMember[companyId=3]", result);
    }
}
