package com.orbit.dao.jdbc;

import com.orbit.dao.PlanetDAO;
import com.orbit.db.ConnectionHandle;
import com.orbit.db.Database;
import com.orbit.exception.DataAccessException;
import com.orbit.model.Planet;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class JdbcPlanetDAO implements PlanetDAO {

    private final Database db;

    public JdbcPlanetDAO(Database db) {
        this.db = db;
    }

    private static final String SELECT = """
            SELECT planet_id, planet_name, planet_type, distance_from_earth,
                   gravity, diameter, atmosphere, description, exploration_status
            FROM planets
            """;

    @Override
    public Planet create(Planet p) {
        String sql = """
                INSERT INTO planets (planet_name, planet_type, distance_from_earth,
                                     gravity, diameter, atmosphere, description, exploration_status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING planet_id
                """;
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            bind(ps, p);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) p.setPlanetId(rs.getLong(1));
            }
            return p;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to create destination: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Planet> findById(long id) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(SELECT + " WHERE planet_id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find destination: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Planet> findByName(String name) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(SELECT + " WHERE lower(planet_name) = lower(?)")) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find destination: " + e.getMessage(), e);
        }
    }

    @Override
    public List<Planet> findAll() {
        return filter(null, null);
    }

    @Override
    public List<Planet> search(String keyword) {
        return filter(keyword, null);
    }

    @Override
    public List<Planet> filter(String keyword, String planetType) {
        StringBuilder sql = new StringBuilder(SELECT).append(" WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (planet_name ILIKE ? OR COALESCE(planet_type,'') ILIKE ? OR COALESCE(description,'') ILIKE ?)");
            String like = "%" + keyword.trim() + "%";
            params.add(like); params.add(like); params.add(like);
        }
        if (planetType != null && !planetType.isBlank()) {
            sql.append(" AND planet_type ILIKE ?");
            params.add("%" + planetType.trim() + "%");
        }
        sql.append(" ORDER BY COALESCE(distance_from_earth, 999999999999999) ASC, planet_name ASC");
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
            List<Planet> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to query destinations: " + e.getMessage(), e);
        }
    }

    @Override
    public void update(Planet p) {
        String sql = """
                UPDATE planets
                SET planet_name = ?, planet_type = ?, distance_from_earth = ?,
                    gravity = ?, diameter = ?, atmosphere = ?, description = ?, exploration_status = ?
                WHERE planet_id = ?
                """;
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            bind(ps, p);
            ps.setLong(9, p.getPlanetId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update destination: " + e.getMessage(), e);
        }
    }

    @Override
    public void delete(long id) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement("DELETE FROM planets WHERE planet_id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to delete destination: " + e.getMessage(), e);
        }
    }

    @Override
    public int countAll() {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement("SELECT COUNT(*) FROM planets");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to count destinations: " + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Integer> countByType() {
        String sql = "SELECT COALESCE(planet_type, 'Other') AS t, COUNT(*) FROM planets GROUP BY t ORDER BY COUNT(*) DESC";
        Map<String, Integer> map = new LinkedHashMap<>();
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) map.put(rs.getString(1), rs.getInt(2));
            return map;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to group destinations: " + e.getMessage(), e);
        }
    }

    private static void bind(PreparedStatement ps, Planet p) throws SQLException {
        ps.setString(1, p.getPlanetName());
        setStr(ps, 2, p.getPlanetType());
        if (p.getDistanceFromEarth() == null) ps.setNull(3, Types.NUMERIC); else ps.setBigDecimal(3, p.getDistanceFromEarth());
        if (p.getGravity() == null) ps.setNull(4, Types.NUMERIC); else ps.setBigDecimal(4, p.getGravity());
        if (p.getDiameter() == null) ps.setNull(5, Types.NUMERIC); else ps.setBigDecimal(5, p.getDiameter());
        setStr(ps, 6, p.getAtmosphere());
        setStr(ps, 7, p.getDescription());
        setStr(ps, 8, p.getExplorationStatus());
    }

    private static void setStr(PreparedStatement ps, int idx, String val) throws SQLException {
        if (val == null) ps.setNull(idx, Types.VARCHAR); else ps.setString(idx, val);
    }

    private static Planet map(ResultSet rs) throws SQLException {
        Planet p = new Planet();
        p.setPlanetId(rs.getLong("planet_id"));
        p.setPlanetName(rs.getString("planet_name"));
        p.setPlanetType(rs.getString("planet_type"));
        p.setDistanceFromEarth(rs.getBigDecimal("distance_from_earth"));
        p.setGravity(rs.getBigDecimal("gravity"));
        p.setDiameter(rs.getBigDecimal("diameter"));
        p.setAtmosphere(rs.getString("atmosphere"));
        p.setDescription(rs.getString("description"));
        p.setExplorationStatus(rs.getString("exploration_status"));
        return p;
    }
}
