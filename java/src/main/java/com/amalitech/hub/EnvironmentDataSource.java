package com.amalitech.hub;

import javax.sql.DataSource;
import org.postgresql.ds.PGSimpleDataSource;

/** Builds a PostgreSQL data source from environment variables, so no credential is in code. */
final class EnvironmentDataSource {

    private static final String USER_VARIABLE = "HUB_DB_USER";
    private static final String PASSWORD_VARIABLE = "HUB_DB_PASSWORD";

    private EnvironmentDataSource() {
    }

    /**
     * Reads the JDBC URL from the named variable, and the user and password from the shared
     * variables.
     */
    static DataSource create(String urlVariable) {
        PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setUrl(required(urlVariable));
        dataSource.setUser(required(USER_VARIABLE));
        dataSource.setPassword(required(PASSWORD_VARIABLE));
        return dataSource;
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Environment variable " + name + " is not set");
        }
        return value;
    }
}
