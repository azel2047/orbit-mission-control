package com.orbit.dao.jdbc;

import com.orbit.dao.AstronautDAO;
import com.orbit.db.ConnectionHandle;
import com.orbit.db.Database;
import com.orbit.exception.DataAccessException;
import com.orbit.model.Astronaut;
import com.orbit.model.AstronautStatus;
import com.orbit.model.MedicalStatus;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcAstronautDAO implements AstronautDAO {

    private final Database db;

    public JdbcAstronautDAO(Database db) {
        this.db = db;
    }

    private static final String SELECT = """
            SELECT astronaut_id, full_name, nationality, gender, date_of_birth,
                   specialization, experience_years, medical_status, status, created_at
            FROM astronauts
            """;

    @Override
    public Astronaut create(Astronaut a) {
        String sql = """
                INSERT INTO astronauts (full_name, nationality, gender, date_of_birth,
                                        specialization, experience_years, medical_status, status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING astronaut_id, created_at
                """;
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            bind(ps, a);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    a.setAstronautId(rs.getLong(1));
                    Timestamp ts = rs.getTimestamp(2);
                    a.setCreatedAt(ts != null ? ts.toLocalDateTime() : null);
                }
            }
            return a;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to create astronaut: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Astronaut> findById(long id) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(SELECT + " WHERE astronaut_id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find astronaut: " + e.getMessage(), e);
        }
    }

    @Override
    public List<Astronaut> findAll() {
        return filter(null, null);
    }

    @Override
    public List<Astronaut> search(String keyword) {
        return filter(keyword, null);
    }

    @Override
    public List<Astronaut> filter(String keyword, AstronautStatus status) {
        StringBuilder sql = new StringBuilder(SELECT).append(" WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (full_name ILIKE ? OR COALESCE(nationality,'') ILIKE ? OR COALESCE(specialization,'') ILIKE ?)");
            String like = "%" + keyword.trim() + "%";
            params.add(like); params.add(like); params.add(like);
        }
        if (status != null) {
            sql.append(" AND status = ?");
            params.add(status.name());
        }
        sql.append(" ORDER BY full_name ASC");
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
            List<Astronaut> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to query astronauts: " + e.getMessage(), e);
        }
    }

    @Override
    public void update(Astronaut a) {
        String sql = """
                UPDATE astronauts
                SET full_name = ?, nationality = ?, gender = ?, date_of_birth = ?,
                    specialization = ?, experience_years = ?, medical_status = ?, status = ?
                WHERE astronaut_id = ?
                """;
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            bind(ps, a);
            ps.setLong(9, a.getAstronautId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update astronaut: " + e.getMessage(), e);
        }
    }

    @Override
    public void updateStatus(long astronautId, AstronautStatus status) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(
                     "UPDATE astronauts SET status = ? WHERE astronaut_id = ?")) {
            ps.setString(1, status.name());
            ps.setLong(2, astronautId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update astronaut status: " + e.getMessage(), e);
        }
    }

    @Override
    public void delete(long id) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement("DELETE FROM astronauts WHERE astronaut_id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to delete astronaut: " + e.getMessage(), e);
        }
    }

    @Override
    public int countAll() {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement("SELECT COUNT(*) FROM astronauts");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to count astronauts: " + e.getMessage(), e);
        }
    }

    @Override
    public int countByStatus(AstronautStatus status) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement("SELECT COUNT(*) FROM astronauts WHERE status = ?")) {
            ps.setString(1, status.name());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to count astronauts: " + e.getMessage(), e);
        }
    }

    private static void bind(PreparedStatement ps, Astronaut a) throws SQLException {
        ps.setString(1, a.getFullName());
        setStr(ps, 2, a.getNationality());
        setStr(ps, 3, a.getGender());
        if (a.getDateOfBirth() == null) ps.setNull(4, Types.DATE); else ps.setDate(4, Date.valueOf(a.getDateOfBirth()));
        setStr(ps, 5, a.getSpecialization());
        ps.setInt(6, a.getExperienceYears());
        if (a.getMedicalStatus() == null) ps.setNull(7, Types.VARCHAR); else ps.setString(7, a.getMedicalStatus().name());
        ps.setString(8, a.getStatus().name());
    }

    private static void setStr(PreparedStatement ps, int idx, String val) throws SQLException {
        if (val == null) ps.setNull(idx, Types.VARCHAR); else ps.setString(idx, val);
    }

    private static Astronaut map(ResultSet rs) throws SQLException {
        Astronaut a = new Astronaut();
        a.setAstronautId(rs.getLong("astronaut_id"));
        a.setFullName(rs.getString("full_name"));
        a.setNationality(rs.getString("nationality"));
        a.setGender(rs.getString("gender"));
        Date dob = rs.getDate("date_of_birth");
        a.setDateOfBirth(dob != null ? dob.toLocalDate() : null);
        a.setSpecialization(rs.getString("specialization"));
        a.setExperienceYears(rs.getInt("experience_years"));
        String med = rs.getString("medical_status");
        a.setMedicalStatus(med != null ? MedicalStatus.valueOf(med) : null);
        a.setStatus(AstronautStatus.valueOf(rs.getString("status")));
        Timestamp ts = rs.getTimestamp("created_at");
        a.setCreatedAt(ts != null ? ts.toLocalDateTime() : null);
        return a;
    }
}
