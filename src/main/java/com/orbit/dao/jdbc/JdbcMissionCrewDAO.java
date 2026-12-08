package com.orbit.dao.jdbc;

import com.orbit.dao.MissionCrewDAO;
import com.orbit.db.ConnectionHandle;
import com.orbit.db.Database;
import com.orbit.exception.DataAccessException;
import com.orbit.model.AstronautStatus;
import com.orbit.model.MissionCrew;
import com.orbit.model.MissionStatus;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcMissionCrewDAO implements MissionCrewDAO {

    private final Database db;

    public JdbcMissionCrewDAO(Database db) {
        this.db = db;
    }

    private static final String SELECT = """
            SELECT mc.crew_id, mc.mission_id, mc.astronaut_id, mc.crew_role, mc.assigned_at,
                   m.mission_code, m.mission_name, m.mission_status,
                   a.full_name AS astronaut_name, a.specialization AS astronaut_spec, a.status AS astronaut_status
            FROM mission_crews mc
            JOIN missions m ON m.mission_id = mc.mission_id
            JOIN astronauts a ON a.astronaut_id = mc.astronaut_id
            """;

    @Override
    public MissionCrew create(MissionCrew c) {
        String sql = """
                INSERT INTO mission_crews (mission_id, astronaut_id, crew_role)
                VALUES (?, ?, ?)
                RETURNING crew_id, assigned_at
                """;
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            ps.setLong(1, c.getMissionId());
            ps.setLong(2, c.getAstronautId());
            ps.setString(3, c.getCrewRole());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    c.setCrewId(rs.getLong(1));
                    Timestamp ts = rs.getTimestamp(2);
                    c.setAssignedAt(ts != null ? ts.toLocalDateTime() : null);
                }
            }
            return findById(c.getCrewId()).orElse(c);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to assign crew member: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<MissionCrew> findById(long id) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(SELECT + " WHERE mc.crew_id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find crew assignment: " + e.getMessage(), e);
        }
    }

    @Override
    public List<MissionCrew> findAll() {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(SELECT + " ORDER BY mc.assigned_at DESC");
             ResultSet rs = ps.executeQuery()) {
            List<MissionCrew> list = new ArrayList<>();
            while (rs.next()) list.add(map(rs));
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to list crew assignments: " + e.getMessage(), e);
        }
    }

    @Override
    public List<MissionCrew> findByMission(long missionId) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(
                     SELECT + " WHERE mc.mission_id = ? ORDER BY mc.assigned_at ASC")) {
            ps.setLong(1, missionId);
            List<MissionCrew> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to list mission crew: " + e.getMessage(), e);
        }
    }

    @Override
    public List<MissionCrew> findByAstronaut(long astronautId) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(
                     SELECT + " WHERE mc.astronaut_id = ? ORDER BY m.launch_date DESC NULLS LAST")) {
            ps.setLong(1, astronautId);
            List<MissionCrew> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to load astronaut mission history: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean exists(long missionId, long astronautId) {
        String sql = "SELECT 1 FROM mission_crews WHERE mission_id = ? AND astronaut_id = ?";
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            ps.setLong(1, missionId);
            ps.setLong(2, astronautId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to check crew assignment: " + e.getMessage(), e);
        }
    }

    @Override
    public int countByMission(long missionId) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(
                     "SELECT COUNT(*) FROM mission_crews WHERE mission_id = ?")) {
            ps.setLong(1, missionId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to count mission crew: " + e.getMessage(), e);
        }
    }

    @Override
    public List<MissionCrew> findOverlappingActiveAssignments(long astronautId, LocalDate start, LocalDate end, long excludeMissionId) {
        // Two date ranges [aStart, aEnd] and [bStart, bEnd] overlap unless one ends strictly before the other starts.
        // Open-ended dates are treated as overlapping when both missions are active.
        String sql = SELECT + """
                WHERE mc.astronaut_id = ?
                  AND mc.mission_id <> ?
                  AND m.mission_status IN ('PLANNED', 'PREPARATION', 'READY', 'IN_PROGRESS')
                  AND (
                        ?::date IS NULL OR m.launch_date IS NULL
                        OR (COALESCE(m.return_date, DATE '9999-12-31') >= ?::date
                            AND m.launch_date <= COALESCE(?::date, DATE '9999-12-31'))
                  )
                """;
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            ps.setLong(1, astronautId);
            ps.setLong(2, excludeMissionId);
            Date s = start != null ? Date.valueOf(start) : null;
            Date e = end != null ? Date.valueOf(end) : null;
            ps.setDate(3, s);
            ps.setDate(4, s);
            ps.setDate(5, e);
            List<MissionCrew> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
            return list;
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to check overlapping assignments: " + ex.getMessage(), ex);
        }
    }

    @Override
    public void updateRole(long crewId, String crewRole) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(
                     "UPDATE mission_crews SET crew_role = ? WHERE crew_id = ?")) {
            ps.setString(1, crewRole);
            ps.setLong(2, crewId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update crew role: " + e.getMessage(), e);
        }
    }

    @Override
    public void delete(long id) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement("DELETE FROM mission_crews WHERE crew_id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to remove crew member: " + e.getMessage(), e);
        }
    }

    @Override
    public int countAll() {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement("SELECT COUNT(*) FROM mission_crews");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to count crew assignments: " + e.getMessage(), e);
        }
    }

    private static MissionCrew map(ResultSet rs) throws SQLException {
        MissionCrew c = new MissionCrew();
        c.setCrewId(rs.getLong("crew_id"));
        c.setMissionId(rs.getLong("mission_id"));
        c.setAstronautId(rs.getLong("astronaut_id"));
        c.setCrewRole(rs.getString("crew_role"));
        Timestamp ts = rs.getTimestamp("assigned_at");
        c.setAssignedAt(ts != null ? ts.toLocalDateTime() : null);
        c.setMissionCode(rs.getString("mission_code"));
        c.setMissionName(rs.getString("mission_name"));
        c.setMissionStatus(MissionStatus.fromDb(rs.getString("mission_status")));
        c.setAstronautName(rs.getString("astronaut_name"));
        c.setAstronautSpecialization(rs.getString("astronaut_spec"));
        c.setAstronautStatus(AstronautStatus.valueOf(rs.getString("astronaut_status")));
        return c;
    }
}
