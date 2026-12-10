package com.amalitech.hub;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Objects;
import javax.sql.DataSource;

/**
 * Opens connections on behalf of one staff member, so the database's audit trigger
 * records that person against every change made through them.
 *
 *  <p>The setting lasts for the whole session. A connection pool would hand the next caller a
 *  connection still carrying this staff ID, so adding a pool means resetting it on every checkout.
 */
public final class StaffConnectionSource implements ConnectionSource {

    private static final String SET_STAFF_ID = "SELECT set_config('hub.staff_id', ?, false)";

    private final DataSource dataSource;
    private final int staffId;

    public StaffConnectionSource(DataSource dataSource, int staffId) {
        Require.positive(staffId, "staffId");
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
        this.staffId = staffId;
    }

    @Override
    public Connection open() throws SQLException {
        Connection connection = dataSource.getConnection();
        try {
            setStaffId(connection);
            return connection;
        } catch (SQLException e) {
            closeAfterFailure(connection, e);
            throw e;
        }
    }

    private void setStaffId(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SET_STAFF_ID)) {
            statement.setString(1, String.valueOf(staffId));
            statement.execute();
        }
    }

    private static void closeAfterFailure(Connection connection, SQLException failure) {
        try {
            connection.close();
        } catch (SQLException closeFailure) {
            failure.addSuppressed(closeFailure);
        }
    }
}
