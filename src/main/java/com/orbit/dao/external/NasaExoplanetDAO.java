package com.orbit.dao.external;

import com.orbit.db.ConnectionHandle;
import com.orbit.db.Database;
import com.orbit.exception.DataAccessException;
import com.orbit.model.external.NasaExoplanet;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class NasaExoplanetDAO {

    private final Database db;

    public NasaExoplanetDAO(Database db) { this.db = db; }

    public void upsert(NasaExoplanet e) {
        String sql = """
                INSERT INTO nasa_exoplanets
                  (external_id, planet_name, host_star, radius_earth, mass_earth, orbital_period_d,
                   discovery_year, discovery_method, data_source, source_url, retrieved_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                ON CONFLICT (external_id) DO UPDATE SET
                  host_star = EXCLUDED.host_star,
                  radius_earth = EXCLUDED.radius_earth,
                  mass_earth = EXCLUDED.mass_earth,
                  orbital_period_d = EXCLUDED.orbital_period_d,
                  discovery_year = EXCLUDED.discovery_year,
                  discovery_method = EXCLUDED.discovery_method,
                  source_url = EXCLUDED.source_url,
                  updated_at = CURRENT_TIMESTAMP
                """;
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            ps.setString(1, e.externalId());
            ps.setString(2, e.planetName());
            ps.setString(3, e.hostStar());
            if (e.radiusEarth() == null) ps.setNull(4, Types.NUMERIC); else ps.setBigDecimal(4, e.radiusEarth());
            if (e.massEarth() == null) ps.setNull(5, Types.NUMERIC); else ps.setBigDecimal(5, e.massEarth());
            if (e.orbitalPeriodDays() == null) ps.setNull(6, Types.NUMERIC); else ps.setBigDecimal(6, e.orbitalPeriodDays());
            if (e.discoveryYear() == null) ps.setNull(7, Types.INTEGER); else ps.setInt(7, e.discoveryYear());
            ps.setString(8, e.discoveryMethod());
            ps.setString(9, e.dataSource());
            ps.setString(10, e.sourceUrl());
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to upsert exoplanet: " + ex.getMessage(), ex);
        }
    }

    public List<NasaExoplanet> findRecent(int limit) {
        String sql = "SELECT * FROM nasa_exoplanets ORDER BY discovery_year DESC NULLS LAST, planet_name ASC LIMIT ?";
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            ps.setInt(1, limit);
            List<NasaExoplanet> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
            return list;
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to load exoplanets: " + ex.getMessage(), ex);
        }
    }

    public int countAll() {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement("SELECT COUNT(*) FROM nasa_exoplanets");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to count exoplanets: " + ex.getMessage(), ex);
        }
    }

    private static NasaExoplanet map(ResultSet rs) throws SQLException {
        int yr = rs.getInt("discovery_year");
        Integer year = rs.wasNull() ? null : yr;
        Timestamp r = rs.getTimestamp("retrieved_at");
        Timestamp u = rs.getTimestamp("updated_at");
        return new NasaExoplanet(
                rs.getLong("exoplanet_id"),
                rs.getString("external_id"),
                rs.getString("planet_name"),
                rs.getString("host_star"),
                rs.getBigDecimal("radius_earth"),
                rs.getBigDecimal("mass_earth"),
                rs.getBigDecimal("orbital_period_d"),
                year,
                rs.getString("discovery_method"),
                rs.getString("data_source"),
                rs.getString("source_url"),
                r != null ? r.toLocalDateTime() : null,
                u != null ? u.toLocalDateTime() : null);
    }
}
