package com.orbit.dao.external;

import com.orbit.db.ConnectionHandle;
import com.orbit.db.Database;
import com.orbit.exception.DataAccessException;
import com.orbit.model.external.NasaSyncLog;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Optional;

public class NasaSyncLogDAO {

    private final Database db;

    public NasaSyncLogDAO(Database db) { this.db = db; }

    public void record(String serviceName, String status, int recordsSynced, long durationMs, String errorMessage) {
        String sql = """
                INSERT INTO nasa_sync_logs (service_name, status, records_synced, duration_ms, error_message)
                VALUES (?, ?, ?, ?, ?)
                """;
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            ps.setString(1, serviceName);
            ps.setString(2, status);
            ps.setInt(3, recordsSynced);
            ps.setLong(4, durationMs);
            ps.setString(5, errorMessage);
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to record sync log: " + ex.getMessage(), ex);
        }
    }

    public Optional<NasaSyncLog> findLatestForService(String serviceName) {
        String sql = "SELECT * FROM nasa_sync_logs WHERE service_name = ? ORDER BY synced_at DESC, sync_id DESC LIMIT 1";
        return queryOne(sql, serviceName);
    }

    public Optional<NasaSyncLog> findLatestSuccessForService(String serviceName) {
        String sql = "SELECT * FROM nasa_sync_logs WHERE service_name = ? AND status = 'SUCCESS' ORDER BY synced_at DESC, sync_id DESC LIMIT 1";
        return queryOne(sql, serviceName);
    }

    private Optional<NasaSyncLog> queryOne(String sql, String serviceName) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            ps.setString(1, serviceName);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                Timestamp ts = rs.getTimestamp("synced_at");
                return Optional.of(new NasaSyncLog(
                        rs.getLong("sync_id"),
                        rs.getString("service_name"),
                        rs.getString("status"),
                        rs.getInt("records_synced"),
                        rs.getLong("duration_ms"),
                        rs.getString("error_message"),
                        ts != null ? ts.toLocalDateTime() : null));
            }
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to read sync log: " + ex.getMessage(), ex);
        }
    }
}
