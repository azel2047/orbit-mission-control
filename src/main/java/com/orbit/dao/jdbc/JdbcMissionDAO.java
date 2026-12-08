package com.orbit.dao.jdbc;

import com.orbit.dao.MissionDAO;
import com.orbit.db.ConnectionHandle;
import com.orbit.db.Database;
import com.orbit.exception.DataAccessException;
import com.orbit.model.Mission;
import com.orbit.model.MissionStatus;
import com.orbit.model.Priority;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class JdbcMissionDAO implements MissionDAO {

    private final Database db;

    public JdbcMissionDAO(Database db) {
        this.db = db;
    }

    private static final String SELECT = """
            SELECT m.mission_id, m.mission_code, m.mission_name, m.spacecraft_id, m.planet_id,
                   m.created_by, m.mission_type, m.launch_date, m.return_date, m.mission_status,
                   m.priority, m.objectives, m.budget, m.created_at, m.updated_at,
                   s.spacecraft_name, s.capacity AS spacecraft_capacity,
                   p.planet_name, u.username AS created_by_username,
                   (SELECT COUNT(*) FROM mission_crews mc WHERE mc.mission_id = m.mission_id) AS crew_count
            FROM missions m
            LEFT JOIN spacecrafts s ON s.spacecraft_id = m.spacecraft_id
            JOIN planets p ON p.planet_id = m.planet_id
            LEFT JOIN users u ON u.user_id = m.created_by
            """;

    @Override
    public Mission create(Mission m) {
        String sql = """
                INSERT INTO missions (mission_code, mission_name, spacecraft_id, planet_id, created_by,
                                      mission_type, launch_date, return_date, mission_status, priority,
                                      objectives, budget)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING mission_id, created_at, updated_at
                """;
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            bind(ps, m);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    m.setMissionId(rs.getLong(1));
                    Timestamp c = rs.getTimestamp(2);
                    Timestamp u = rs.getTimestamp(3);
                    m.setCreatedAt(c != null ? c.toLocalDateTime() : null);
                    m.setUpdatedAt(u != null ? u.toLocalDateTime() : null);
                }
            }
            return findById(m.getMissionId()).orElse(m);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to create mission: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Mission> findById(long id) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(SELECT + " WHERE m.mission_id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find mission: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Mission> findByCode(String code) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(SELECT + " WHERE upper(m.mission_code) = upper(?)")) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find mission: " + e.getMessage(), e);
        }
    }

    @Override
    public List<Mission> findAll() {
        return filter(null, null, null, null, null, "launch_date", false, 500, 0);
    }

    @Override
    public List<Mission> search(String keyword) {
        return filter(keyword, null, null, null, null, "launch_date", false, 500, 0);
    }

    @Override
    public List<Mission> filter(String keyword, MissionStatus status, Long planetId,
                                LocalDate launchFrom, LocalDate launchTo,
                                String sortBy, boolean ascending, int limit, int offset) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> params = new ArrayList<>();
        appendWhere(where, params, keyword, status, planetId, launchFrom, launchTo);
        String orderCol = switch (sortBy == null ? "" : sortBy) {
            case "code" -> "m.mission_code";
            case "name" -> "m.mission_name";
            case "status" -> "m.mission_status";
            case "budget" -> "COALESCE(m.budget, 0)";
            case "priority" -> "CASE m.priority WHEN 'CRITICAL' THEN 4 WHEN 'HIGH' THEN 3 WHEN 'MEDIUM' THEN 2 ELSE 1 END";
            default -> "COALESCE(m.launch_date, DATE '9999-12-31')";
        };
        String dir = ascending ? "ASC" : "DESC";
        String sql = SELECT + where + " ORDER BY " + orderCol + " " + dir + ", m.mission_id DESC LIMIT ? OFFSET ?";
        params.add(limit > 0 ? limit : 100);
        params.add(Math.max(offset, 0));
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            bindParams(ps, params);
            List<Mission> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to query missions: " + e.getMessage(), e);
        }
    }

    @Override
    public int countFiltered(String keyword, MissionStatus status, Long planetId,
                             LocalDate launchFrom, LocalDate launchTo) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> params = new ArrayList<>();
        appendWhere(where, params, keyword, status, planetId, launchFrom, launchTo);
        String sql = "SELECT COUNT(*) FROM missions m JOIN planets p ON p.planet_id = m.planet_id" + where;
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            bindParams(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to count missions: " + e.getMessage(), e);
        }
    }

    private static void appendWhere(StringBuilder where, List<Object> params,
                                    String keyword, MissionStatus status, Long planetId,
                                    LocalDate launchFrom, LocalDate launchTo) {
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (m.mission_code ILIKE ? OR m.mission_name ILIKE ? OR p.planet_name ILIKE ? OR COALESCE(m.objectives,'') ILIKE ?)");
            String like = "%" + keyword.trim() + "%";
            params.add(like); params.add(like); params.add(like); params.add(like);
        }
        if (status != null) {
            where.append(" AND m.mission_status = ?");
            params.add(status.name());
        }
        if (planetId != null) {
            where.append(" AND m.planet_id = ?");
            params.add(planetId);
        }
        if (launchFrom != null) {
            where.append(" AND m.launch_date >= ?");
            params.add(Date.valueOf(launchFrom));
        }
        if (launchTo != null) {
            where.append(" AND m.launch_date <= ?");
            params.add(Date.valueOf(launchTo));
        }
    }

    @Override
    public List<Mission> findByPlanet(long planetId) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(
                     SELECT + " WHERE m.planet_id = ? ORDER BY m.launch_date DESC NULLS LAST")) {
            ps.setLong(1, planetId);
            List<Mission> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to load missions for destination: " + e.getMessage(), e);
        }
    }

    @Override
    public List<Mission> findBySpacecraft(long spacecraftId) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(
                     SELECT + " WHERE m.spacecraft_id = ? ORDER BY m.launch_date DESC NULLS LAST")) {
            ps.setLong(1, spacecraftId);
            List<Mission> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to load missions for spacecraft: " + e.getMessage(), e);
        }
    }

    @Override
    public List<Mission> findUpcomingLaunches(int limit) {
        String sql = SELECT + """
                WHERE m.mission_status IN ('READY', 'PREPARATION', 'PLANNED')
                  AND m.launch_date IS NOT NULL
                ORDER BY m.launch_date ASC
                LIMIT ?
                """;
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            ps.setInt(1, limit);
            List<Mission> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to load upcoming launches: " + e.getMessage(), e);
        }
    }

    @Override
    public void update(Mission m) {
        String sql = """
                UPDATE missions
                SET mission_code = ?, mission_name = ?, spacecraft_id = ?, planet_id = ?, created_by = ?,
                    mission_type = ?, launch_date = ?, return_date = ?, mission_status = ?, priority = ?,
                    objectives = ?, budget = ?
                WHERE mission_id = ?
                """;
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            bind(ps, m);
            ps.setLong(13, m.getMissionId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update mission: " + e.getMessage(), e);
        }
    }

    @Override
    public void updateStatus(long missionId, MissionStatus status) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(
                     "UPDATE missions SET mission_status = ? WHERE mission_id = ?")) {
            ps.setString(1, status.name());
            ps.setLong(2, missionId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update mission status: " + e.getMessage(), e);
        }
    }

    @Override
    public void delete(long id) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement("DELETE FROM missions WHERE mission_id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to delete mission: " + e.getMessage(), e);
        }
    }

    @Override
    public int countAll() {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement("SELECT COUNT(*) FROM missions");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to count missions: " + e.getMessage(), e);
        }
    }

    @Override
    public Map<MissionStatus, Integer> countByStatus() {
        Map<MissionStatus, Integer> map = new EnumMap<>(MissionStatus.class);
        for (MissionStatus st : MissionStatus.values()) map.put(st, 0);
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(
                     "SELECT mission_status, COUNT(*) FROM missions GROUP BY mission_status");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                map.put(MissionStatus.valueOf(rs.getString(1)), rs.getInt(2));
            }
            return map;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to group missions: " + e.getMessage(), e);
        }
    }

    private static void bind(PreparedStatement ps, Mission m) throws SQLException {
        ps.setString(1, m.getMissionCode());
        ps.setString(2, m.getMissionName());
        if (m.getSpacecraftId() == null) ps.setNull(3, Types.BIGINT); else ps.setLong(3, m.getSpacecraftId());
        ps.setLong(4, m.getPlanetId());
        if (m.getCreatedBy() == null) ps.setNull(5, Types.BIGINT); else ps.setLong(5, m.getCreatedBy());
        if (m.getMissionType() == null) ps.setNull(6, Types.VARCHAR); else ps.setString(6, m.getMissionType());
        if (m.getLaunchDate() == null) ps.setNull(7, Types.DATE); else ps.setDate(7, Date.valueOf(m.getLaunchDate()));
        if (m.getReturnDate() == null) ps.setNull(8, Types.DATE); else ps.setDate(8, Date.valueOf(m.getReturnDate()));
        ps.setString(9, m.getMissionStatus().name());
        if (m.getPriority() == null) ps.setNull(10, Types.VARCHAR); else ps.setString(10, m.getPriority().name());
        if (m.getObjectives() == null) ps.setNull(11, Types.VARCHAR); else ps.setString(11, m.getObjectives());
        if (m.getBudget() == null) ps.setNull(12, Types.NUMERIC); else ps.setBigDecimal(12, m.getBudget());
    }

    private static void bindParams(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
    }

    private static Mission map(ResultSet rs) throws SQLException {
        Mission m = new Mission();
        m.setMissionId(rs.getLong("mission_id"));
        m.setMissionCode(rs.getString("mission_code"));
        m.setMissionName(rs.getString("mission_name"));
        long sc = rs.getLong("spacecraft_id");
        m.setSpacecraftId(rs.wasNull() ? null : sc);
        m.setPlanetId(rs.getLong("planet_id"));
        long cb = rs.getLong("created_by");
        m.setCreatedBy(rs.wasNull() ? null : cb);
        m.setMissionType(rs.getString("mission_type"));
        Date ld = rs.getDate("launch_date");
        m.setLaunchDate(ld != null ? ld.toLocalDate() : null);
        Date rd = rs.getDate("return_date");
        m.setReturnDate(rd != null ? rd.toLocalDate() : null);
        m.setMissionStatus(MissionStatus.fromDb(rs.getString("mission_status")));
        String prio = rs.getString("priority");
        m.setPriority(prio != null ? Priority.valueOf(prio) : Priority.MEDIUM);
        m.setObjectives(rs.getString("objectives"));
        m.setBudget(rs.getBigDecimal("budget"));
        Timestamp c = rs.getTimestamp("created_at");
        m.setCreatedAt(c != null ? c.toLocalDateTime() : null);
        Timestamp u = rs.getTimestamp("updated_at");
        m.setUpdatedAt(u != null ? u.toLocalDateTime() : null);
        m.setSpacecraftName(rs.getString("spacecraft_name"));
        int cap = rs.getInt("spacecraft_capacity");
        m.setSpacecraftCapacity(rs.wasNull() ? null : cap);
        m.setPlanetName(rs.getString("planet_name"));
        m.setCreatedByUsername(rs.getString("created_by_username"));
        m.setCrewCount(rs.getInt("crew_count"));
        return m;
    }
}
