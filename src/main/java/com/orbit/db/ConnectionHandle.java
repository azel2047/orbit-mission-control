package com.orbit.db;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * AutoCloseable wrapper that only closes the underlying connection when it owns it
 * (i.e. when it is not part of an outer transaction).
 */
public final class ConnectionHandle implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(ConnectionHandle.class);

    private final Connection connection;
    private final boolean owned;

    ConnectionHandle(Connection connection, boolean owned) {
        this.connection = connection;
        this.owned = owned;
    }

    public Connection connection() {
        return connection;
    }

    @Override
    public void close() {
        if (!owned) return;
        try {
            connection.close();
        } catch (SQLException e) {
            log.warn("Failed to close connection", e);
        }
    }
}
