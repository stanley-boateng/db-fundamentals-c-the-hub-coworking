package com.amalitech.hub;

import java.sql.Connection;
import java.sql.SQLException;

/** Hands out database connections that are ready for the repositories to use. */
public interface ConnectionSource {

    /** Opens a new connection; the caller must close it. */
    Connection open() throws SQLException;
}
