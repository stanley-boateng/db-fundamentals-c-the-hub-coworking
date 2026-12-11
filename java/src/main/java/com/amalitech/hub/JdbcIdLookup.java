package com.amalitech.hub;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;

/**
 * Finds the ID of a staff member or resource by name, for callers that know records by name
 * only. Exception messages leave the name out, since a staff name is personal data.
 */
public final class JdbcIdLookup {

    private static final String STAFF_ID_BY_NAME =
            "SELECT staff_id FROM staff WHERE full_name = ?";
    private static final String RESOURCE_ID_BY_NAME =
            "SELECT resource_id FROM resource WHERE name = ?";

    private final ConnectionSource connections;

    public JdbcIdLookup(ConnectionSource connections) {
        this.connections = Objects.requireNonNull(connections, "connections");
    }

    /**
     * Returns the ID of the only staff member with this full name. Staff names are not unique,
     * so a name shared by several staff members is refused rather than guessed.
     *
     * @throws RecordNotFoundException if no staff member has the name
     * @throws DataAccessException if several do, or the lookup fails
     */
    public int staffId(String fullName) {
        return onlyIdNamed(STAFF_ID_BY_NAME, fullName, "staff member");
    }

    /**
     * Returns the ID of the room or desk with this name.
     *
     * @throws RecordNotFoundException if no resource has the name
     * @throws DataAccessException if the lookup fails
     */
    public int resourceId(String name) {
        return onlyIdNamed(RESOURCE_ID_BY_NAME, name, "resource");
    }

    private int onlyIdNamed(String sql, String name, String kind) {
        Require.text(name, "name");
        try (Connection connection = connections.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, name);
            try (ResultSet rows = statement.executeQuery()) {
                return onlyId(rows, kind);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not look up a " + kind + " by name", e);
        }
    }

    private static int onlyId(ResultSet rows, String kind) throws SQLException {
        if (!rows.next()) {
            throw new RecordNotFoundException("No " + kind + " has the given name");
        }
        int id = rows.getInt(1);
        if (rows.next()) {
            throw new DataAccessException("More than one " + kind + " has the given name");
        }
        return id;
    }
}
