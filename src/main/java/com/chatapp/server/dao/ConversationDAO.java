package com.chatapp.server.dao;

import com.chatapp.common.model.Conversation;
import com.chatapp.common.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class ConversationDAO {
    private final DatabaseManager database;

    public ConversationDAO(DatabaseManager database) {
        this.database = database;
    }

    public Conversation create(String type, String name, long creatorId, List<Long> memberIds) throws SQLException {
        try (Connection c = database.getConnection()) {
            c.setAutoCommit(false);
            try {
                long conversationId;
                String sql = "INSERT INTO conversations(type, name, creator_id) VALUES(?,?,?)";
                try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, type);
                    if (name == null) ps.setNull(2, Types.VARCHAR);
                    else ps.setString(2, name);
                    ps.setLong(3, creatorId);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("Không tạo được cuộc hội thoại");
                        conversationId = keys.getLong(1);
                    }
                }
                String memberSql = "INSERT OR IGNORE INTO conversation_members(conversation_id, user_id, role) VALUES(?,?,?)";
                try (PreparedStatement ps = c.prepareStatement(memberSql)) {
                    for (Long memberId : memberIds) {
                        ps.setLong(1, conversationId);
                        ps.setLong(2, memberId);
                        ps.setString(3, memberId == creatorId ? "ADMIN" : "MEMBER");
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                c.commit();
                return findById(conversationId).orElseThrow();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(true);
            }
        }
    }

    public java.util.Optional<Conversation> findById(long id) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT * FROM conversations WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? java.util.Optional.of(map(rs)) : java.util.Optional.empty();
            }
        }
    }

    public java.util.Optional<Conversation> findPrivate(long userA, long userB) throws SQLException {
        String sql = """
                SELECT c.* FROM conversations c
                JOIN conversation_members m1 ON m1.conversation_id = c.id AND m1.user_id = ?
                JOIN conversation_members m2 ON m2.conversation_id = c.id AND m2.user_id = ?
                WHERE c.type = 'PRIVATE'
                LIMIT 1
                """;
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userA);
            ps.setLong(2, userB);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? java.util.Optional.of(map(rs)) : java.util.Optional.empty();
            }
        }
    }

    public List<Conversation> listForUser(long userId) throws SQLException {
        String sql = """
                SELECT c.* FROM conversations c
                JOIN conversation_members cm ON cm.conversation_id = c.id
                WHERE cm.user_id = ?
                ORDER BY cm.is_pinned DESC, c.id DESC
                """;
        List<Conversation> result = new ArrayList<>();
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(map(rs));
            }
        }
        return result;
    }

    public List<User> members(long conversationId) throws SQLException {
        String sql = """
                SELECT u.* FROM conversation_members cm JOIN users u ON u.id = cm.user_id
                WHERE cm.conversation_id = ?
                ORDER BY cm.role = 'ADMIN' DESC, u.display_name COLLATE NOCASE
                """;
        List<User> result = new ArrayList<>();
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, conversationId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    User user = new User();
                    user.id = rs.getLong("id");
                    user.username = rs.getString("username");
                    user.displayName = rs.getString("display_name");
                    user.avatarPath = rs.getString("avatar_path");
                    user.bio = rs.getString("bio");
                    user.status = rs.getString("status");
                    user.lastSeen = rs.getString("last_seen");
                    result.add(user);
                }
            }
        }
        return result;
    }

    public List<Long> memberIds(long conversationId) throws SQLException {
        List<Long> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT user_id FROM conversation_members WHERE conversation_id = ?")) {
            ps.setLong(1, conversationId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(rs.getLong(1));
            }
        }
        return result;
    }

    public List<Long> adminIds(long conversationId) throws SQLException {
        List<Long> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT user_id FROM conversation_members WHERE conversation_id = ? AND role = 'ADMIN'")) {
            ps.setLong(1, conversationId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(rs.getLong(1));
            }
        }
        return result;
    }

    public boolean isMember(long conversationId, long userId) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT 1 FROM conversation_members WHERE conversation_id = ? AND user_id = ?")) {
            ps.setLong(1, conversationId);
            ps.setLong(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean isAdmin(long conversationId, long userId) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT 1 FROM conversation_members WHERE conversation_id = ? AND user_id = ? AND role = 'ADMIN'")) {
            ps.setLong(1, conversationId);
            ps.setLong(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public String role(long conversationId, long userId) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT role FROM conversation_members WHERE conversation_id = ? AND user_id = ?")) {
            ps.setLong(1, conversationId);
            ps.setLong(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    public void addMembers(long conversationId, List<Long> userIds) throws SQLException {
        String sql = "INSERT OR IGNORE INTO conversation_members(conversation_id, user_id, role) VALUES(?,?, 'MEMBER')";
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            for (Long userId : userIds) {
                ps.setLong(1, conversationId);
                ps.setLong(2, userId);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    public void removeMember(long conversationId, long userId) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "DELETE FROM conversation_members WHERE conversation_id = ? AND user_id = ?")) {
            ps.setLong(1, conversationId);
            ps.setLong(2, userId);
            ps.executeUpdate();
        }
    }

    public void updateName(long conversationId, String name) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("UPDATE conversations SET name = ? WHERE id = ?")) {
            ps.setString(1, name);
            ps.setLong(2, conversationId);
            ps.executeUpdate();
        }
    }

    public void promoteAdmin(long conversationId, long userId) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE conversation_members SET role = 'ADMIN' WHERE conversation_id = ? AND user_id = ?")) {
            ps.setLong(1, conversationId);
            ps.setLong(2, userId);
            ps.executeUpdate();
        }
    }

    public void setPinned(long conversationId, long userId, boolean pinned) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE conversation_members SET is_pinned = ? WHERE conversation_id = ? AND user_id = ?")) {
            ps.setInt(1, pinned ? 1 : 0);
            ps.setLong(2, conversationId);
            ps.setLong(3, userId);
            ps.executeUpdate();
        }
    }

    public long lastReadMessageId(long conversationId, long userId) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT last_read_message_id FROM conversation_members WHERE conversation_id = ? AND user_id = ?")) {
            ps.setLong(1, conversationId);
            ps.setLong(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        }
    }

    public void setLastRead(long conversationId, long userId, long messageId) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     UPDATE conversation_members
                     SET last_read_message_id = MAX(last_read_message_id, ?)
                     WHERE conversation_id = ? AND user_id = ?
                     """)) {
            ps.setLong(1, messageId);
            ps.setLong(2, conversationId);
            ps.setLong(3, userId);
            ps.executeUpdate();
        }
    }

    public int countGroups() throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM conversations WHERE type = 'GROUP'");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    public void deleteIfEmpty(long conversationId) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "DELETE FROM conversations WHERE id = ? AND NOT EXISTS "
                             + "(SELECT 1 FROM conversation_members WHERE conversation_id = ?)")) {
            ps.setLong(1, conversationId);
            ps.setLong(2, conversationId);
            ps.executeUpdate();
        }
    }

    private Conversation map(ResultSet rs) throws SQLException {
        Conversation conversation = new Conversation();
        conversation.id = rs.getLong("id");
        conversation.type = rs.getString("type");
        conversation.name = rs.getString("name");
        conversation.avatarPath = rs.getString("avatar_path");
        conversation.creatorId = rs.getLong("creator_id");
        conversation.createdAt = rs.getString("created_at");
        return conversation;
    }
}
