package com.orbit.dao.jdbc;

import com.orbit.dao.UserDAO;
import com.orbit.db.ConnectionHandle;
import com.orbit.db.Database;
import com.orbit.exception.DataAccessException;
import com.orbit.model.Role;
import com.orbit.model.User;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcUserDAO implements UserDAO {

    private final Database db;

    public JdbcUserDAO(Database db) {
        this.db = db;
    }

    private static final String SELECT = """
            SELECT user_id, username, password, full_name, email, role,
                   is_active, must_change_password, created_at
            FROM users
            """;

    @Override
    public User create(User u) {
        String sql = """
                INSERT INTO users (username, password, full_name, email, role, is_active, must_change_password)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                RETURNING user_id, created_at
                """;
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            ps.setString(1, u.getUsername());
            ps.setString(2, u.getPasswordHash());
            ps.setString(3, u.getFullName());
            if (u.getEmail() == null) ps.setNull(4, Types.VARCHAR); else ps.setString(4, u.getEmail());
            ps.setString(5, u.getRole().name());
            ps.setBoolean(6, u.isActive());
            ps.setBoolean(7, u.isMustChangePassword());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    u.setUserId(rs.getLong(1));
                    Timestamp ts = rs.getTimestamp(2);
                    u.setCreatedAt(ts != null ? ts.toLocalDateTime() : null);
                }
            }
            return u;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to create user: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<User> findById(long id) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(SELECT + " WHERE user_id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find user: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<User> findByUsername(String username) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(SELECT + " WHERE lower(username) = lower(?)")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to look up user: " + e.getMessage(), e);
        }
    }

    @Override
    public List<User> findAll() {
        return search(null, null);
    }

    @Override
    public List<User> search(String keyword, Role roleFilter) {
        StringBuilder sql = new StringBuilder(SELECT).append(" WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (username ILIKE ? OR full_name ILIKE ? OR COALESCE(email,'') ILIKE ?)");
            String like = "%" + keyword.trim() + "%";
            params.add(like); params.add(like); params.add(like);
        }
        if (roleFilter != null) {
            sql.append(" AND role = ?");
            params.add(roleFilter.name());
        }
        sql.append(" ORDER BY user_id ASC");
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
            List<User> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to query users: " + e.getMessage(), e);
        }
    }

    @Override
    public void update(User u) {
        String sql = """
                UPDATE users SET username = ?, full_name = ?, email = ?, role = ?, is_active = ?
                WHERE user_id = ?
                """;
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            ps.setString(1, u.getUsername());
            ps.setString(2, u.getFullName());
            if (u.getEmail() == null) ps.setNull(3, Types.VARCHAR); else ps.setString(3, u.getEmail());
            ps.setString(4, u.getRole().name());
            ps.setBoolean(5, u.isActive());
            ps.setLong(6, u.getUserId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update user: " + e.getMessage(), e);
        }
    }

    @Override
    public void updatePassword(long userId, String passwordHash, boolean mustChangePassword) {
        String sql = "UPDATE users SET password = ?, must_change_password = ? WHERE user_id = ?";
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            ps.setString(1, passwordHash);
            ps.setBoolean(2, mustChangePassword);
            ps.setLong(3, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update password: " + e.getMessage(), e);
        }
    }

    @Override
    public void setActive(long userId, boolean active) {
        String sql = "UPDATE users SET is_active = ? WHERE user_id = ?";
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            ps.setBoolean(1, active);
            ps.setLong(2, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update user status: " + e.getMessage(), e);
        }
    }

    @Override
    public void delete(long id) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement("DELETE FROM users WHERE user_id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to delete user: " + e.getMessage(), e);
        }
    }

    @Override
    public int countAll() {
        return countQuery("SELECT COUNT(*) FROM users");
    }

    @Override
    public int countActiveAdmins() {
        return countQuery("SELECT COUNT(*) FROM users WHERE role = 'ADMIN' AND is_active = TRUE");
    }

    private int countQuery(String sql) {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to count users: " + e.getMessage(), e);
        }
    }

    private static User map(ResultSet rs) throws SQLException {
        Timestamp ts = rs.getTimestamp("created_at");
        return new User(
                rs.getLong("user_id"),
                rs.getString("username"),
                rs.getString("password"),
                rs.getString("full_name"),
                rs.getString("email"),
                Role.valueOf(rs.getString("role")),
                rs.getBoolean("is_active"),
                rs.getBoolean("must_change_password"),
                ts != null ? ts.toLocalDateTime() : null);
    }
}
