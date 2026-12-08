package com.orbit.dao.external;

import com.orbit.db.ConnectionHandle;
import com.orbit.db.Database;
import com.orbit.exception.DataAccessException;
import com.orbit.model.external.NasaPlanetaryPosition;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class NasaPlanetaryPositionDAO {

    private final Database db;

    public NasaPlanetaryPositionDAO(Database db) { this.db = db; }

    public void upsert(NasaPlanetaryPosition p) {
        String sql = """
                INSERT INTO nasa_planetary_positions
                  (external_id, body_code, body_name, observation_date, right_ascension, declination,
                   distance_au, distance_km, range_rate_kps, data_source, source_url, retrieved_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                ON CONFLICT (external_id) DO UPDATE SET
                  right_ascension = EXCLUDED.right_ascension,
                  declination = EXCLUDED.declination,
                  distance_au = EXCLUDED.distance_au,
                  distance_km = EXCLUDED.distance_km,
                  range_rate_kps = EXCLUDED.range_rate_kps,
                  source_url = EXCLUDED.source_url,
                  updated_at = CURRENT_TIMESTAMP
                """;
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            ps.setString(1, p.externalId());
            ps.setString(2, p.bodyCode());
            ps.setString(3, p.bodyName());
            ps.setDate(4, Date.valueOf(p.observationDate()));
            ps.setString(5, p.rightAscension());
            ps.setString(6, p.declination());
            if (p.distanceAu() == null) ps.setNull(7, Types.NUMERIC); else ps.setBigDecimal(7, p.distanceAu());
            if (p.distanceKm() == null) ps.setNull(8, Types.NUMERIC); else ps.setBigDecimal(8, p.distanceKm());
            if (p.rangeRateKps() == null) ps.setNull(9, Types.NUMERIC); else ps.setBigDecimal(9, p.rangeRateKps());
            ps.setString(10, p.dataSource());
            ps.setString(11, p.sourceUrl());
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to upsert planetary position: " + ex.getMessage(), ex);
        }
    }

    /** Latest computed ephemeris per celestial body. */
    public List<NasaPlanetaryPosition> findLatestPerBody() {
        String sql = """
                SELECT DISTINCT ON (body_code) *
                FROM nasa_planetary_positions
                ORDER BY body_code, observation_date DESC, updated_at DESC
                """;
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<NasaPlanetaryPosition> list = new ArrayList<>();
            while (rs.next()) list.add(map(rs));
            list.sort((a, b) -> {
                if (a.distanceAu() == null && b.distanceAu() == null) return a.bodyName().compareTo(b.bodyName());
                if (a.distanceAu() == null) return 1;
                if (b.distanceAu() == null) return -1;
                return a.distanceAu().compareTo(b.distanceAu());
            });
            return list;
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to load planetary positions: " + ex.getMessage(), ex);
        }
    }

    public int countAll() {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement("SELECT COUNT(*) FROM nasa_planetary_positions");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to count planetary positions: " + ex.getMessage(), ex);
        }
    }

    private static NasaPlanetaryPosition map(ResultSet rs) throws SQLException {
        Date d = rs.getDate("observation_date");
        Timestamp r = rs.getTimestamp("retrieved_at");
        Timestamp u = rs.getTimestamp("updated_at");
        return new NasaPlanetaryPosition(
                rs.getLong("position_id"),
                rs.getString("external_id"),
                rs.getString("body_code"),
                rs.getString("body_name"),
                d != null ? d.toLocalDate() : null,
                rs.getString("right_ascension"),
                rs.getString("declination"),
                rs.getBigDecimal("distance_au"),
                rs.getBigDecimal("distance_km"),
                rs.getBigDecimal("range_rate_kps"),
                rs.getString("data_source"),
                rs.getString("source_url"),
                r != null ? r.toLocalDateTime() : null,
                u != null ? u.toLocalDateTime() : null);
    }
}
