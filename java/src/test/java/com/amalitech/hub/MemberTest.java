package com.amalitech.hub;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class MemberTest {

    @Test
    void constructor_Throws_WhenMemberIdBelowOne() {
        assertThrows(IllegalArgumentException.class,
                () -> new Member(0, null, "Ama Mensah", "ama@example.com"));
    }

    @Test
    void constructor_Throws_WhenCompanyIdBelowOne() {
        assertThrows(IllegalArgumentException.class,
                () -> new Member(1, 0, "Ama Mensah", "ama@example.com"));
    }

    @Test
    void constructor_Throws_WhenNameBlank() {
        assertThrows(IllegalArgumentException.class,
                () -> new Member(1, null, " ", "ama@example.com"));
    }

    @Test
    void constructor_Throws_WhenEmailBlank() {
        assertThrows(IllegalArgumentException.class,
                () -> new Member(1, null, "Ama Mensah", " "));
    }

    @Test
    void toString_ShowsIdOnly() {
        Member sut = new Member(7, null, "Ama Mensah", "ama@example.com");

        String result = sut.toString();

        assertAll(
                () -> assertEquals("Member[memberId=7]", result),
                () -> assertFalse(result.contains("Ama Mensah")),
                () -> assertFalse(result.contains("ama@example.com")));
    }
}
