package com.orbit.dao.jdbc;

import com.orbit.dao.SpacecraftDAO;
import com.orbit.db.ConnectionHandle;
import com.orbit.db.Database;
import com.orbit.exception.DataAccessException;
import com.orbit.model.Spacecraft;
import com.orbit.model.SpacecraftStatus;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcSpacecraftDAO implements SpacecraftDAO {

    private final Database db;

    public JdbcSpacecraftDAO(Database db) {
        this.db = db;
    }

    private static final String SELECT = """
            SELECT spacecraft_id, spacecraft_name, model, manufacturer, capacity,
                   fuel_capacity, launch_count, operational_status, description, created_at
            FROM spacecrafts
            """;

    @Override
    public Spacecraft create(Spacecraft s) {
        String sql = """
                INSERT INTO spacecrafts (spacecraft_name, model, manufacturer, capacity,
                                         fuel_capacity, launch_count, operational_status, description)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING spacecraft_id, created_at
                """;
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            bind(ps, s);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    s.setSpacecraftId(rs.getLong(1));
                    Timestamp ts = rs.getTimestamp(2);
                    s.setCreatedAt(ts != null ? ts.toLocalDateTime() : null);
                }
            }
            return s;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to create spacecraft: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Spacecraft> findById(long id) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(SELECT + " WHERE spacecraft_id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find spacecraft: " + e.getMessage(), e);
        }
    }

    @Override
    public List<Spacecraft> findAll() {
        return filter(null, null);
    }

    @Override
    public List<Spacecraft> search(String keyword) {
        return filter(keyword, null);
    }

    @Override
    public List<Spacecraft> filter(String keyword, SpacecraftStatus status) {
        StringBuilder sql = new StringBuilder(SELECT).append(" WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (spacecraft_name ILIKE ? OR COALESCE(model,'') ILIKE ? OR COALESCE(manufacturer,'') ILIKE ?)");
            String like = "%" + keyword.trim() + "%";
            params.add(like); params.add(like); params.add(like);
        }
        if (status != null) {
            sql.append(" AND operational_status = ?");
            params.add(status.name());
        }
        sql.append(" ORDER BY spacecraft_name ASC");
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
            List<Spacecraft> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to query spacecraft: " + e.getMessage(), e);
        }
    }

    @Override
    public void update(Spacecraft s) {
        String sql = """
                UPDATE spacecrafts
                SET spacecraft_name = ?, model = ?, manufacturer = ?, capacity = ?,
                    fuel_capacity = ?, launch_count = ?, operational_status = ?, description = ?
                WHERE spacecraft_id = ?
                """;
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            bind(ps, s);
            ps.setLong(9, s.getSpacecraftId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update spacecraft: " + e.getMessage(), e);
        }
    }

    @Override
    public void incrementLaunchCount(long spacecraftId) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(
                     "UPDATE spacecrafts SET launch_count = launch_count + 1 WHERE spacecraft_id = ?")) {
            ps.setLong(1, spacecraftId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to increment launch count: " + e.getMessage(), e);
        }
    }

    @Override
    public void delete(long id) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement("DELETE FROM spacecrafts WHERE spacecraft_id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to delete spacecraft: " + e.getMessage(), e);
        }
    }

    @Override
    public int countAll() {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement("SELECT COUNT(*) FROM spacecrafts");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to count spacecraft: " + e.getMessage(), e);
        }
    }

    @Override
    public int countByStatus(SpacecraftStatus status) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement("SELECT COUNT(*) FROM spacecrafts WHERE operational_status = ?")) {
            ps.setString(1, status.name());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to count spacecraft: " + e.getMessage(), e);
        }
    }

    private static void bind(PreparedStatement ps, Spacecraft s) throws SQLException {
        ps.setString(1, s.getSpacecraftName());
        setStr(ps, 2, s.getModel());
        setStr(ps, 3, s.getManufacturer());
        ps.setInt(4, s.getCapacity());
        if (s.getFuelCapacity() == null) ps.setNull(5, Types.NUMERIC); else ps.setBigDecimal(5, s.getFuelCapacity());
        ps.setInt(6, s.getLaunchCount());
        ps.setString(7, s.getOperationalStatus().name());
        setStr(ps, 8, s.getDescription());
    }

    private static void setStr(PreparedStatement ps, int idx, String val) throws SQLException {
        if (val == null) ps.setNull(idx, Types.VARCHAR); else ps.setString(idx, val);
    }

    private static Spacecraft map(ResultSet rs) throws SQLException {
        Spacecraft s = new Spacecraft();
        s.setSpacecraftId(rs.getLong("spacecraft_id"));
        s.setSpacecraftName(rs.getString("spacecraft_name"));
        s.setModel(rs.getString("model"));
        s.setManufacturer(rs.getString("manufacturer"));
        s.setCapacity(rs.getInt("capacity"));
        s.setFuelCapacity(rs.getBigDecimal("fuel_capacity"));
        s.setLaunchCount(rs.getInt("launch_count"));
        String st = rs.getString("operational_status");
        s.setOperationalStatus(st != null ? SpacecraftStatus.valueOf(st) : SpacecraftStatus.OPERATIONAL);
        s.setDescription(rs.getString("description"));
        Timestamp ts = rs.getTimestamp("created_at");
        s.setCreatedAt(ts != null ? ts.toLocalDateTime() : null);
        return s;
    }
}
