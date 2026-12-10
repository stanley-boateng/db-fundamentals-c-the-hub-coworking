package com.amalitech.hub;

import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class NewMemberTest {

    @Test
    void blankName_IsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new NewMember(null, " ", "ama@example.com"));
    }

    @Test
    void missingEmail_IsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new NewMember(null, "Ama Mensah", null));
    }

    @Test
    void companyIdBelowOne_IsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new NewMember(0, "Ama Mensah", "ama@example.com"));
    }
}
