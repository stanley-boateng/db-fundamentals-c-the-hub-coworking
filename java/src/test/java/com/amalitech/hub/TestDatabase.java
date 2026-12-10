package com.amalitech.hub;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import javax.sql.DataSource;
import org.postgresql.ds.PGSimpleDataSource;

final class TestDatabase {

    private static final String TEST_DATABASE_SUFFIX = "_test";
    private static final String SCHEMA_FILE_PROPERTY = "hub.schema.file";

    private TestDatabase() {
    }

    static DataSource dataSource() {
        PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setUrl(requiredEnvironment("HUB_TEST_DB_URL"));
        dataSource.setUser(requiredEnvironment("HUB_DB_USER"));
        dataSource.setPassword(requiredEnvironment("HUB_DB_PASSWORD"));
        return dataSource;
    }

    static void rebuild() {
        try (Connection connection = dataSource().getConnection();
             Statement statement = connection.createStatement()) {
            refuseUnlessTestDatabase(statement);
            statement.execute("DROP SCHEMA public CASCADE; CREATE SCHEMA public;");
            statement.execute(Files.readString(schemaFile()));
        } catch (SQLException | IOException e) {
            throw new IllegalStateException("Could not rebuild the test database", e);
        }
    }

    static int insertStaff(String fullName) {
        return insertReturningId(
                "INSERT INTO staff (full_name) VALUES (?) RETURNING staff_id", fullName);
    }

    static int insertCompany(String name) {
        return insertReturningId(
                "INSERT INTO company (name) VALUES (?) RETURNING company_id", name);
    }

    static int insertResource(String name, String resourceType) {
        return insertReturningId(
                "INSERT INTO resource (name, resource_type) VALUES (?, ?) RETURNING resource_id",
                name, resourceType);
    }

    private static int insertReturningId(String sql, String... values) {
        try (Connection connection = dataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) {
                statement.setString(i + 1, values[i]);
            }
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                return rows.getInt(1);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not insert test data", e);
        }
    }

    private static void refuseUnlessTestDatabase(Statement statement) throws SQLException {
        try (ResultSet rows = statement.executeQuery("SELECT current_database()")) {
            rows.next();
            String name = rows.getString(1);
            if (!name.endsWith(TEST_DATABASE_SUFFIX)) {
                throw new IllegalStateException("Refusing to wipe database " + name
                        + ": its name must end in " + TEST_DATABASE_SUFFIX);
            }
        }
    }

    private static Path schemaFile() {
        String path = System.getProperty(SCHEMA_FILE_PROPERTY);
        if (path == null) {
            throw new IllegalStateException("System property " + SCHEMA_FILE_PROPERTY + " is not set");
        }
        return Path.of(path);
    }

    private static String requiredEnvironment(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Environment variable " + name + " is not set");
        }
        return value;
    }
}
