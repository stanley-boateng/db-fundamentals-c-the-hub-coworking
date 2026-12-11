package com.amalitech.hub;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

class MemberTest {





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
