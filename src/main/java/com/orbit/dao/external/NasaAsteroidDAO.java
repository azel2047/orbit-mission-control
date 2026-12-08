package com.orbit.dao.external;

import com.orbit.db.ConnectionHandle;
import com.orbit.db.Database;
import com.orbit.exception.DataAccessException;
import com.orbit.model.external.NasaAsteroid;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class NasaAsteroidDAO {

    private final Database db;

    public NasaAsteroidDAO(Database db) { this.db = db; }

    public void upsert(NasaAsteroid a) {
        String sql = """
                INSERT INTO nasa_asteroids
                  (external_id, name, designation, orbit_class, diameter_min_km, diameter_max_km,
                   relative_velocity_kps, miss_distance_km, close_approach_date, potentially_hazardous,
                   orbital_period_days, eccentricity, semi_major_axis_au, data_source, source_url,
                   retrieved_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                ON CONFLICT (external_id) DO UPDATE SET
                  name = EXCLUDED.name,
                  designation = COALESCE(EXCLUDED.designation, nasa_asteroids.designation),
                  orbit_class = COALESCE(EXCLUDED.orbit_class, nasa_asteroids.orbit_class),
                  diameter_min_km = COALESCE(EXCLUDED.diameter_min_km, nasa_asteroids.diameter_min_km),
                  diameter_max_km = COALESCE(EXCLUDED.diameter_max_km, nasa_asteroids.diameter_max_km),
                  relative_velocity_kps = COALESCE(EXCLUDED.relative_velocity_kps, nasa_asteroids.relative_velocity_kps),
                  miss_distance_km = COALESCE(EXCLUDED.miss_distance_km, nasa_asteroids.miss_distance_km),
                  close_approach_date = COALESCE(EXCLUDED.close_approach_date, nasa_asteroids.close_approach_date),
                  potentially_hazardous = EXCLUDED.potentially_hazardous,
                  orbital_period_days = COALESCE(EXCLUDED.orbital_period_days, nasa_asteroids.orbital_period_days),
                  eccentricity = COALESCE(EXCLUDED.eccentricity, nasa_asteroids.eccentricity),
                  semi_major_axis_au = COALESCE(EXCLUDED.semi_major_axis_au, nasa_asteroids.semi_major_axis_au),
                  data_source = EXCLUDED.data_source,
                  source_url = COALESCE(EXCLUDED.source_url, nasa_asteroids.source_url),
                  updated_at = CURRENT_TIMESTAMP
                """;
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            ps.setString(1, a.externalId());
            ps.setString(2, a.name());
            ps.setString(3, a.designation());
            ps.setString(4, a.orbitClass());
            if (a.diameterMinKm() == null) ps.setNull(5, Types.NUMERIC); else ps.setBigDecimal(5, a.diameterMinKm());
            if (a.diameterMaxKm() == null) ps.setNull(6, Types.NUMERIC); else ps.setBigDecimal(6, a.diameterMaxKm());
            if (a.relativeVelocityKps() == null) ps.setNull(7, Types.NUMERIC); else ps.setBigDecimal(7, a.relativeVelocityKps());
            if (a.missDistanceKm() == null) ps.setNull(8, Types.NUMERIC); else ps.setBigDecimal(8, a.missDistanceKm());
            if (a.closeApproachDate() == null) ps.setNull(9, Types.DATE); else ps.setDate(9, Date.valueOf(a.closeApproachDate()));
            ps.setBoolean(10, a.potentiallyHazardous());
            if (a.orbitalPeriodDays() == null) ps.setNull(11, Types.NUMERIC); else ps.setBigDecimal(11, a.orbitalPeriodDays());
            if (a.eccentricity() == null) ps.setNull(12, Types.NUMERIC); else ps.setBigDecimal(12, a.eccentricity());
            if (a.semiMajorAxisAu() == null) ps.setNull(13, Types.NUMERIC); else ps.setBigDecimal(13, a.semiMajorAxisAu());
            ps.setString(14, a.dataSource());
            ps.setString(15, a.sourceUrl());
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to upsert asteroid: " + ex.getMessage(), ex);
        }
    }

    public List<NasaAsteroid> findUpcomingApproaches(int limit) {
        String sql = """
                SELECT * FROM nasa_asteroids
                ORDER BY (close_approach_date IS NULL) ASC, close_approach_date ASC, miss_distance_km ASC NULLS LAST
                LIMIT ?
                """;
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            ps.setInt(1, limit);
            List<NasaAsteroid> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
            return list;
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to load asteroids: " + ex.getMessage(), ex);
        }
    }

    public List<NasaAsteroid> findSbdbBodies(int limit) {
        String sql = """
                SELECT * FROM nasa_asteroids
                WHERE orbit_class IS NOT NULL OR semi_major_axis_au IS NOT NULL
                ORDER BY updated_at DESC LIMIT ?
                """;
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            ps.setInt(1, limit);
            List<NasaAsteroid> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
            return list;
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to load SBDB bodies: " + ex.getMessage(), ex);
        }
    }

    public int countAll() {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement("SELECT COUNT(*) FROM nasa_asteroids");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to count asteroids: " + ex.getMessage(), ex);
        }
    }

    private static NasaAsteroid map(ResultSet rs) throws SQLException {
        Date d = rs.getDate("close_approach_date");
        Timestamp r = rs.getTimestamp("retrieved_at");
        Timestamp u = rs.getTimestamp("updated_at");
        return new NasaAsteroid(
                rs.getLong("asteroid_id"),
                rs.getString("external_id"),
                rs.getString("name"),
                rs.getString("designation"),
                rs.getString("orbit_class"),
                rs.getBigDecimal("diameter_min_km"),
                rs.getBigDecimal("diameter_max_km"),
                rs.getBigDecimal("relative_velocity_kps"),
                rs.getBigDecimal("miss_distance_km"),
                d != null ? d.toLocalDate() : null,
                rs.getBoolean("potentially_hazardous"),
                rs.getBigDecimal("orbital_period_days"),
                rs.getBigDecimal("eccentricity"),
                rs.getBigDecimal("semi_major_axis_au"),
                rs.getString("data_source"),
                rs.getString("source_url"),
                r != null ? r.toLocalDateTime() : null,
                u != null ? u.toLocalDateTime() : null);
    }
}
