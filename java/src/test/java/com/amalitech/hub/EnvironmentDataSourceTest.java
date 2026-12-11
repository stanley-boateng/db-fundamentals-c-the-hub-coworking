package com.amalitech.hub;

import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class EnvironmentDataSourceTest {

    @Test
    void create_Throws_WhenUrlVariableIsNotSet() {
        assertThrows(IllegalStateException.class,
                () -> EnvironmentDataSource.create("HUB_VARIABLE_THAT_IS_NEVER_SET"));
    }

    // pom.xml sets this variable to a single space for the test run.
    @Test
    void create_Throws_WhenUrlVariableIsBlank() {
        assertThrows(IllegalStateException.class,
                () -> EnvironmentDataSource.create("HUB_TEST_BLANK_VARIABLE"));
    }
}
