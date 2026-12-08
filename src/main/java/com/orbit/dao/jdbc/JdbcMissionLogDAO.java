package com.orbit.dao.jdbc;

import com.orbit.dao.MissionLogDAO;
import com.orbit.db.ConnectionHandle;
import com.orbit.db.Database;
import com.orbit.exception.DataAccessException;
import com.orbit.model.MissionLog;
import com.orbit.model.Severity;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcMissionLogDAO implements MissionLogDAO {

    private final Database db;

    public JdbcMissionLogDAO(Database db) {
        this.db = db;
    }

    private static final String SELECT = """
            SELECT l.log_id, l.mission_id, l.created_by, l.log_date, l.log_type,
                   l.severity, l.title, l.description,
                   m.mission_code, m.mission_name, u.username AS created_by_username
            FROM mission_logs l
            JOIN missions m ON m.mission_id = l.mission_id
            LEFT JOIN users u ON u.user_id = l.created_by
            """;

    @Override
    public MissionLog create(MissionLog l) {
        String sql = """
                INSERT INTO mission_logs (mission_id, created_by, log_date, log_type, severity, title, description)
                VALUES (?, ?, COALESCE(?, CURRENT_TIMESTAMP), ?, ?, ?, ?)
                RETURNING log_id, log_date
                """;
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            ps.setLong(1, l.getMissionId());
            if (l.getCreatedBy() == null) ps.setNull(2, Types.BIGINT); else ps.setLong(2, l.getCreatedBy());
            if (l.getLogDate() == null) ps.setNull(3, Types.TIMESTAMP); else ps.setTimestamp(3, Timestamp.valueOf(l.getLogDate()));
            ps.setString(4, l.getLogType());
            ps.setString(5, l.getSeverity().name());
            ps.setString(6, l.getTitle());
            ps.setString(7, l.getDescription());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    l.setLogId(rs.getLong(1));
                    Timestamp ts = rs.getTimestamp(2);
                    l.setLogDate(ts != null ? ts.toLocalDateTime() : null);
                }
            }
            return findById(l.getLogId()).orElse(l);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to create mission log: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<MissionLog> findById(long id) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(SELECT + " WHERE l.log_id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find mission log: " + e.getMessage(), e);
        }
    }

    @Override
    public List<MissionLog> findAll() {
        return filter(null, null, null, null);
    }

    @Override
    public List<MissionLog> findRecent(int limit) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(
                     SELECT + " ORDER BY l.log_date DESC, l.log_id DESC LIMIT ?")) {
            ps.setInt(1, limit);
            List<MissionLog> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to load recent mission logs: " + e.getMessage(), e);
        }
    }

    @Override
    public List<MissionLog> findByMission(long missionId) {
        return filter(missionId, null, null, null);
    }

    @Override
    public List<MissionLog> filter(Long missionId, Severity severity, String logType, String keyword) {
        StringBuilder sql = new StringBuilder(SELECT).append(" WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (missionId != null) {
            sql.append(" AND l.mission_id = ?");
            params.add(missionId);
        }
        if (severity != null) {
            sql.append(" AND l.severity = ?");
            params.add(severity.name());
        }
        if (logType != null && !logType.isBlank()) {
            sql.append(" AND l.log_type ILIKE ?");
            params.add(logType.trim());
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (l.title ILIKE ? OR l.description ILIKE ? OR m.mission_code ILIKE ?)");
            String like = "%" + keyword.trim() + "%";
            params.add(like); params.add(like); params.add(like);
        }
        sql.append(" ORDER BY l.log_date DESC, l.log_id DESC");
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
            List<MissionLog> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to filter mission logs: " + e.getMessage(), e);
        }
    }

    @Override
    public void update(MissionLog l) {
        String sql = """
                UPDATE mission_logs
                SET log_type = ?, severity = ?, title = ?, description = ?
                WHERE log_id = ?
                """;
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            ps.setString(1, l.getLogType());
            ps.setString(2, l.getSeverity().name());
            ps.setString(3, l.getTitle());
            ps.setString(4, l.getDescription());
            ps.setLong(5, l.getLogId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update mission log: " + e.getMessage(), e);
        }
    }

    @Override
    public void delete(long id) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement("DELETE FROM mission_logs WHERE log_id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to delete mission log: " + e.getMessage(), e);
        }
    }

    @Override
    public int countAll() {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement("SELECT COUNT(*) FROM mission_logs");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to count mission logs: " + e.getMessage(), e);
        }
    }

    @Override
    public int countBySeverity(Severity severity) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement("SELECT COUNT(*) FROM mission_logs WHERE severity = ?")) {
            ps.setString(1, severity.name());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to count logs by severity: " + e.getMessage(), e);
        }
    }

    private static MissionLog map(ResultSet rs) throws SQLException {
        MissionLog l = new MissionLog();
        l.setLogId(rs.getLong("log_id"));
        l.setMissionId(rs.getLong("mission_id"));
        long cb = rs.getLong("created_by");
        l.setCreatedBy(rs.wasNull() ? null : cb);
        Timestamp ts = rs.getTimestamp("log_date");
        l.setLogDate(ts != null ? ts.toLocalDateTime() : null);
        l.setLogType(rs.getString("log_type"));
        l.setSeverity(Severity.valueOf(rs.getString("severity")));
        l.setTitle(rs.getString("title"));
        l.setDescription(rs.getString("description"));
        l.setMissionCode(rs.getString("mission_code"));
        l.setMissionName(rs.getString("mission_name"));
        l.setCreatedByUsername(rs.getString("created_by_username"));
        return l;
    }
}
