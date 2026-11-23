package com.chatapp.server.dao;

import com.chatapp.common.model.FriendRequest;
import com.chatapp.common.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class FriendDAO {
    private final DatabaseManager database;

    public FriendDAO(DatabaseManager database) {
        this.database = database;
    }

    public Friendship find(long userA, long userB) throws SQLException {
        long one = Math.min(userA, userB);
        long two = Math.max(userA, userB);
        String sql = "SELECT * FROM friendships WHERE user_id_1 = ? AND user_id_2 = ?";
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, one);
            ps.setLong(2, two);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return new Friendship(rs.getLong("id"), rs.getLong("user_id_1"), rs.getLong("user_id_2"),
                        rs.getString("status"), rs.getLong("action_user_id"), rs.getString("created_at"));
            }
        }
    }

    public Friendship findById(long id) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT * FROM friendships WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return new Friendship(rs.getLong("id"), rs.getLong("user_id_1"), rs.getLong("user_id_2"),
                        rs.getString("status"), rs.getLong("action_user_id"), rs.getString("created_at"));
            }
        }
    }

    public boolean sendRequest(long requesterId, long targetId) throws SQLException {
        Friendship existing = find(requesterId, targetId);
        if (existing != null) return false;
        long one = Math.min(requesterId, targetId);
        long two = Math.max(requesterId, targetId);
        String sql = "INSERT INTO friendships(user_id_1, user_id_2, status, action_user_id) VALUES(?,?, 'PENDING', ?)";
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, one);
            ps.setLong(2, two);
            ps.setLong(3, requesterId);
            ps.executeUpdate();
            return true;
        }
    }

    public boolean respond(long requestId, long userId, boolean accept) throws SQLException {
        Friendship friendship = findById(requestId);
        if (friendship == null || friendship.actionUserId() == userId) return false;
        if (friendship.user1() != userId && friendship.user2() != userId) return false;
        if (!"PENDING".equals(friendship.status())) return false;
        if (!accept) {
            try (Connection c = database.getConnection();
                 PreparedStatement ps = c.prepareStatement("DELETE FROM friendships WHERE id = ?")) {
                ps.setLong(1, requestId);
                return ps.executeUpdate() > 0;
            }
        }
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE friendships SET status = 'ACCEPTED', action_user_id = ? WHERE id = ?")) {
            ps.setLong(1, userId);
            ps.setLong(2, requestId);
            return ps.executeUpdate() > 0;
        }
    }

    public List<User> listFriends(long userId) throws SQLException {
        String sql = """
                SELECT u.* FROM friendships f
                JOIN users u ON u.id = CASE WHEN f.user_id_1 = ? THEN f.user_id_2 ELSE f.user_id_1 END
                WHERE f.status = 'ACCEPTED' AND (f.user_id_1 = ? OR f.user_id_2 = ?)
                ORDER BY u.status = 'OFFLINE', u.display_name COLLATE NOCASE
                """;
        List<User> users = new ArrayList<>();
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setLong(2, userId);
            ps.setLong(3, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) users.add(mapUser(rs));
            }
        }
        return users;
    }

    public List<Long> listFriendIds(long userId) throws SQLException {
        List<Long> ids = new ArrayList<>();
        for (User user : listFriends(userId)) ids.add(user.id);
        return ids;
    }

    public List<FriendRequest> incoming(long userId) throws SQLException {
        String sql = """
                SELECT f.*, u.username, u.display_name, u.avatar_path
                FROM friendships f JOIN users u ON u.id = f.action_user_id
                WHERE f.status = 'PENDING' AND f.action_user_id <> ?
                  AND (f.user_id_1 = ? OR f.user_id_2 = ?)
                ORDER BY f.created_at DESC
                """;
        List<FriendRequest> result = new ArrayList<>();
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setLong(2, userId);
            ps.setLong(3, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    FriendRequest request = new FriendRequest();
                    request.id = rs.getLong("id");
                    request.requesterId = rs.getLong("action_user_id");
                    request.requesterUsername = rs.getString("username");
                    request.requesterName = rs.getString("display_name");
                    request.requesterAvatar = rs.getString("avatar_path");
                    request.targetId = userId;
                    request.status = rs.getString("status");
                    request.createdAt = rs.getString("created_at");
                    result.add(request);
                }
            }
        }
        return result;
    }

    public List<FriendRequest> outgoing(long userId) throws SQLException {
        String sql = """
                SELECT f.*, u.id AS target_user_id, u.username, u.display_name, u.avatar_path
                FROM friendships f JOIN users u ON u.id = CASE WHEN f.user_id_1 = ? THEN f.user_id_2 ELSE f.user_id_1 END
                WHERE f.status = 'PENDING' AND f.action_user_id = ?
                ORDER BY f.created_at DESC
                """;
        List<FriendRequest> result = new ArrayList<>();
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setLong(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    FriendRequest request = new FriendRequest();
                    request.id = rs.getLong("id");
                    request.requesterId = userId;
                    request.targetId = rs.getLong("target_user_id");
                    request.targetName = rs.getString("display_name");
                    request.requesterUsername = rs.getString("username");
                    request.requesterAvatar = rs.getString("avatar_path");
                    request.status = rs.getString("status");
                    request.createdAt = rs.getString("created_at");
                    result.add(request);
                }
            }
        }
        return result;
    }

    public String relation(long currentUserId, long otherUserId) throws SQLException {
        Friendship friendship = find(currentUserId, otherUserId);
        if (friendship == null) return "NONE";
        if ("ACCEPTED".equals(friendship.status())) return "FRIENDS";
        if ("BLOCKED".equals(friendship.status())) return "BLOCKED";
        return friendship.actionUserId() == currentUserId ? "OUTGOING" : "INCOMING";
    }

    public long pendingRequestId(long currentUserId, long otherUserId) throws SQLException {
        Friendship friendship = find(currentUserId, otherUserId);
        return friendship != null && "PENDING".equals(friendship.status()) ? friendship.id : 0L;
    }

    public boolean areFriends(long userA, long userB) throws SQLException {
        return "FRIENDS".equals(relation(userA, userB));
    }

    public User mapUser(ResultSet rs) throws SQLException {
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

    public record Friendship(long id, long user1, long user2, String status, long actionUserId, String createdAt) {
    }
}
