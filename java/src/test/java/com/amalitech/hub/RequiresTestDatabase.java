package com.amalitech.hub;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/**
 * Marks tests that need the PostgreSQL test database. Without HUB_TEST_DB_URL they are
 * reported as skipped rather than failed; the JaCoCo coverage check in verify still fails,
 * because the code they cover is then untested.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@EnabledIfEnvironmentVariable(named = "HUB_TEST_DB_URL", matches = ".*\\S.*",
        disabledReason = "HUB_TEST_DB_URL is not set")
@interface RequiresTestDatabase {
}
