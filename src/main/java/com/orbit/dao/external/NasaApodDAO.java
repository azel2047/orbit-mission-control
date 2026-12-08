package com.orbit.dao.external;

import com.orbit.db.ConnectionHandle;
import com.orbit.db.Database;
import com.orbit.exception.DataAccessException;
import com.orbit.model.external.NasaApodEntry;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class NasaApodDAO {

    private final Database db;

    public NasaApodDAO(Database db) { this.db = db; }

    public NasaApodEntry upsert(NasaApodEntry e) {
        String sql = """
                INSERT INTO nasa_apod_entries
                  (external_id, apod_date, title, explanation, media_type, image_url, hd_image_url,
                   copyright, data_source, source_url, retrieved_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                ON CONFLICT (external_id) DO UPDATE SET
                  title = EXCLUDED.title,
                  explanation = EXCLUDED.explanation,
                  media_type = EXCLUDED.media_type,
                  image_url = EXCLUDED.image_url,
                  hd_image_url = EXCLUDED.hd_image_url,
                  copyright = EXCLUDED.copyright,
                  source_url = EXCLUDED.source_url,
                  updated_at = CURRENT_TIMESTAMP
                RETURNING apod_id, external_id, apod_date, title, explanation, media_type,
                          image_url, hd_image_url, copyright, data_source, source_url, retrieved_at, updated_at
                """;
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            ps.setString(1, e.externalId());
            ps.setDate(2, Date.valueOf(e.apodDate()));
            ps.setString(3, e.title());
            ps.setString(4, e.explanation());
            ps.setString(5, e.mediaType());
            ps.setString(6, e.imageUrl());
            ps.setString(7, e.hdImageUrl());
            ps.setString(8, e.copyright());
            ps.setString(9, e.dataSource());
            ps.setString(10, e.sourceUrl());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : e;
            }
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to upsert APOD entry: " + ex.getMessage(), ex);
        }
    }

    public Optional<NasaApodEntry> findLatest() {
        String sql = "SELECT * FROM nasa_apod_entries ORDER BY apod_date DESC LIMIT 1";
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? Optional.of(map(rs)) : Optional.empty();
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to load latest APOD: " + ex.getMessage(), ex);
        }
    }

    public Optional<NasaApodEntry> findByDate(LocalDate date) {
        String sql = "SELECT * FROM nasa_apod_entries WHERE apod_date = ?";
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(date));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to find APOD by date: " + ex.getMessage(), ex);
        }
    }

    public List<NasaApodEntry> findRecent(int limit) {
        String sql = "SELECT * FROM nasa_apod_entries ORDER BY apod_date DESC LIMIT ?";
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement(sql)) {
            ps.setInt(1, limit);
            List<NasaApodEntry> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
            return list;
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to load APOD history: " + ex.getMessage(), ex);
        }
    }

    public int countAll() {
        try (ConnectionHandle h = db.acquire();
             PreparedStatement ps = h.connection().prepareStatement("SELECT COUNT(*) FROM nasa_apod_entries");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to count APOD entries: " + ex.getMessage(), ex);
        }
    }

    private static NasaApodEntry map(ResultSet rs) throws SQLException {
        Date d = rs.getDate("apod_date");
        Timestamp r = rs.getTimestamp("retrieved_at");
        Timestamp u = rs.getTimestamp("updated_at");
        return new NasaApodEntry(
                rs.getLong("apod_id"),
                rs.getString("external_id"),
                d != null ? d.toLocalDate() : null,
                rs.getString("title"),
                rs.getString("explanation"),
                rs.getString("media_type"),
                rs.getString("image_url"),
                rs.getString("hd_image_url"),
                rs.getString("copyright"),
                rs.getString("data_source"),
                rs.getString("source_url"),
                r != null ? r.toLocalDateTime() : null,
                u != null ? u.toLocalDateTime() : null);
    }
}
