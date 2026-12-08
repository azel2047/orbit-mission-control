package com.orbit.db;

import com.orbit.config.DatabaseConfig;
import com.orbit.exception.DataAccessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Central JDBC access point.
 * <p>
 * DAOs obtain connections through {@link #acquire()}. When a transaction is active on the
 * current thread ({@link #inTransaction(SqlWork)}), every DAO call made inside the work block
 * transparently shares the same {@link Connection}, so multi-table operations commit or roll
 * back atomically.
 */
public class Database {

    private static final Logger log = LoggerFactory.getLogger(Database.class);

    private final DatabaseConfig config;
    private final ThreadLocal<Connection> txConnection = new ThreadLocal<>();

    @FunctionalInterface
    public interface SqlWork<T> {
        T execute(Connection connection) throws SQLException;
    }

    public Database(DatabaseConfig config) {
        this.config = config;
        DriverManager.setLoginTimeout(config.loginTimeoutSeconds());
    }

    public DatabaseConfig getConfig() {
        return config;
    }

    /** Opens a brand-new physical connection. */
    public Connection openConnection() throws SQLException {
        Properties props = new Properties();
        props.setProperty("user", config.username());
        props.setProperty("password", config.password());
        props.setProperty("ApplicationName", "ORBIT Mission Control");
        props.setProperty("connectTimeout", String.valueOf(config.loginTimeoutSeconds()));
        return DriverManager.getConnection(config.url(), props);
    }

    /**
     * Returns a handle to the current transactional connection, or a new auto-commit
     * connection that is closed together with the handle.
     */
    public ConnectionHandle acquire() {
        Connection tx = txConnection.get();
        if (tx != null) {
            return new ConnectionHandle(tx, false);
        }
        try {
            return new ConnectionHandle(openConnection(), true);
        } catch (SQLException e) {
            throw new DataAccessException("Cannot connect to database: " + e.getMessage(), e);
        }
    }

    /** Executes work inside a single transaction (nested calls join the outer transaction). */
    public <T> T inTransaction(SqlWork<T> work) {
        Connection existing = txConnection.get();
        if (existing != null) {
            try {
                return work.execute(existing);
            } catch (SQLException e) {
                throw new DataAccessException("Database operation failed: " + e.getMessage(), e);
            }
        }
        Connection conn = null;
        try {
            conn = openConnection();
            conn.setAutoCommit(false);
            txConnection.set(conn);
            T result = work.execute(conn);
            conn.commit();
            return result;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new DataAccessException("Transaction failed: " + e.getMessage(), e);
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            txConnection.remove();
            if (conn != null) {
                try {
                    conn.close();
                } catch (SQLException e) {
                    log.warn("Failed to close transactional connection", e);
                }
            }
        }
    }

    /** Lightweight connectivity check. */
    public void ping() {
        try (Connection c = openConnection(); var st = c.createStatement()) {
            st.execute("SELECT 1");
        } catch (SQLException e) {
            throw new DataAccessException("Cannot connect to database at " + config.url() + ": " + e.getMessage(), e);
        }
    }

    private static void rollbackQuietly(Connection conn) {
        if (conn == null) return;
        try {
            conn.rollback();
        } catch (SQLException ex) {
            log.warn("Rollback failed", ex);
        }
    }
}
