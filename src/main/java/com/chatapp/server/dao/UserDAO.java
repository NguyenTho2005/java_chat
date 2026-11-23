package com.chatapp.server.dao;

import com.chatapp.common.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class UserDAO {
    private final DatabaseManager database;

    public UserDAO(DatabaseManager database) {
        this.database = database;
    }

    public User create(String username, String passwordHash, String displayName) throws SQLException {
        String sql = "INSERT INTO users(username, password_hash, display_name, status) VALUES(?,?,?, 'OFFLINE')";
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, username);
            ps.setString(2, passwordHash);
            ps.setString(3, displayName);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) return findById(keys.getLong(1)).orElseThrow();
            }
        }
        throw new SQLException("Không thể tạo người dùng");
    }

    public Optional<User> findByUsername(String username) throws SQLException {
        String sql = "SELECT * FROM users WHERE username = ? COLLATE NOCASE";
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public Optional<User> findById(long id) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT * FROM users WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public List<User> search(String query, long excludedUserId) throws SQLException {
        String like = "%" + (query == null ? "" : query.trim()) + "%";
        String sql = """
                SELECT * FROM users
                WHERE id <> ? AND (username LIKE ? COLLATE NOCASE OR display_name LIKE ? COLLATE NOCASE)
                ORDER BY CASE WHEN username = ? COLLATE NOCASE THEN 0 ELSE 1 END, display_name
                LIMIT 40
                """;
        List<User> users = new ArrayList<>();
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, excludedUserId);
            ps.setString(2, like);
            ps.setString(3, like);
            ps.setString(4, query == null ? "" : query.trim());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) users.add(map(rs));
            }
        }
        return users;
    }

    public void updateProfile(long userId, String displayName, String bio, String status, String avatarPath)
            throws SQLException {
        String sql = "UPDATE users SET display_name = ?, bio = ?, status = ?, avatar_path = ? WHERE id = ?";
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, displayName);
            ps.setString(2, bio);
            ps.setString(3, status);
            ps.setString(4, avatarPath);
            ps.setLong(5, userId);
            ps.executeUpdate();
        }
    }

    public void updateStatus(long userId, String status) throws SQLException {
        String sql = "UPDATE users SET status = ?, last_seen = datetime('now') WHERE id = ?";
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setLong(2, userId);
            ps.executeUpdate();
        }
    }

    public void updateAvatar(long userId, String avatarPath) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("UPDATE users SET avatar_path = ? WHERE id = ?")) {
            ps.setString(1, avatarPath);
            ps.setLong(2, userId);
            ps.executeUpdate();
        }
    }

    public int countAll() throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM users");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    public User map(ResultSet rs) throws SQLException {
        User user = new User();
        user.id = rs.getLong("id");
        user.username = rs.getString("username");
        user.passwordHash = rs.getString("password_hash");
        user.displayName = rs.getString("display_name");
        user.avatarPath = rs.getString("avatar_path");
        user.bio = rs.getString("bio");
        user.status = rs.getString("status");
        user.lastSeen = rs.getString("last_seen");
        user.createdAt = rs.getString("created_at");
        return user;
    }
}
