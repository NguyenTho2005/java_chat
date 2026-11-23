package com.chatapp.server.dao;

import com.chatapp.common.model.Attachment;
import com.chatapp.common.model.Message;
import com.chatapp.common.model.User;
import com.chatapp.common.util.AvatarDataUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MessageDAO {
    private final DatabaseManager database;

    public MessageDAO(DatabaseManager database) {
        this.database = database;
    }

    public Message save(long conversationId, long senderId, String msgType, String content, Long replyToId,
                        Attachment attachment) throws SQLException {
        try (Connection c = database.getConnection()) {
            c.setAutoCommit(false);
            try {
                long messageId;
                String sql = """
                        INSERT INTO messages(conversation_id, sender_id, msg_type, content, reply_to_msg_id)
                        VALUES(?,?,?,?,?)
                        """;
                try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setLong(1, conversationId);
                    ps.setLong(2, senderId);
                    ps.setString(3, msgType);
                    ps.setString(4, content);
                    if (replyToId == null || replyToId <= 0) ps.setNull(5, Types.INTEGER);
                    else ps.setLong(5, replyToId);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("Không lưu được tin nhắn");
                        messageId = keys.getLong(1);
                    }
                }
                if (attachment != null) {
                    String insert = """
                            INSERT INTO attachments(message_id, file_name, file_path, file_size, mime_type, duration_sec)
                            VALUES(?,?,?,?,?,?)
                            """;
                    try (PreparedStatement ps = c.prepareStatement(insert, Statement.RETURN_GENERATED_KEYS)) {
                        ps.setLong(1, messageId);
                        ps.setString(2, attachment.fileName);
                        ps.setString(3, attachment.filePath);
                        ps.setLong(4, attachment.fileSize);
                        ps.setString(5, attachment.mimeType);
                        ps.setInt(6, attachment.durationSec);
                        ps.executeUpdate();
                        try (ResultSet keys = ps.getGeneratedKeys()) {
                            if (keys.next()) attachment.id = keys.getLong(1);
                        }
                        attachment.messageId = messageId;
                    }
                }
                c.commit();
                return findById(messageId).orElseThrow();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(true);
            }
        }
    }

    public java.util.Optional<Message> findById(long messageId) throws SQLException {
        String sql = """
                SELECT m.*, u.display_name AS sender_name, u.avatar_path AS sender_avatar
                FROM messages m JOIN users u ON u.id = m.sender_id
                WHERE m.id = ?
                """;
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, messageId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return java.util.Optional.empty();
                Message message = map(rs);
                hydrate(c, message);
                return java.util.Optional.of(message);
            }
        }
    }

    public List<Message> history(long conversationId, long userId, long beforeId, int limit) throws SQLException {
        String sql = """
                SELECT m.*, u.display_name AS sender_name, u.avatar_path AS sender_avatar
                FROM messages m JOIN users u ON u.id = m.sender_id
                WHERE m.conversation_id = ? AND (? = 0 OR m.id < ?)
                  AND NOT EXISTS (SELECT 1 FROM deleted_messages d WHERE d.message_id = m.id AND d.user_id = ?)
                ORDER BY m.id DESC LIMIT ?
                """;
        List<Message> messages = new ArrayList<>();
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, conversationId);
            ps.setLong(2, beforeId);
            ps.setLong(3, beforeId);
            ps.setLong(4, userId);
            ps.setInt(5, Math.max(1, Math.min(limit, 200)));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) messages.add(map(rs));
            }
            Collections.reverse(messages);
            for (Message message : messages) hydrate(c, message);
        }
        return messages;
    }

    public Message latest(long conversationId, long userId) throws SQLException {
        String sql = """
                SELECT m.*, u.display_name AS sender_name, u.avatar_path AS sender_avatar
                FROM messages m JOIN users u ON u.id = m.sender_id
                WHERE m.conversation_id = ?
                  AND NOT EXISTS (SELECT 1 FROM deleted_messages d WHERE d.message_id = m.id AND d.user_id = ?)
                ORDER BY m.id DESC LIMIT 1
                """;
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, conversationId);
            ps.setLong(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                Message message = map(rs);
                hydrate(c, message);
                return message;
            }
        }
    }

    public int unreadCount(long conversationId, long userId) throws SQLException {
        String sql = """
                SELECT COUNT(*) FROM messages m
                JOIN conversation_members cm ON cm.conversation_id = m.conversation_id AND cm.user_id = ?
                WHERE m.conversation_id = ? AND m.sender_id <> ?
                  AND m.id > COALESCE(cm.last_read_message_id, 0)
                  AND NOT EXISTS (SELECT 1 FROM deleted_messages d WHERE d.message_id = m.id AND d.user_id = ?)
                """;
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setLong(2, conversationId);
            ps.setLong(3, userId);
            ps.setLong(4, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public boolean recall(long messageId, long senderId) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE messages SET is_recalled = 1, content = '' WHERE id = ? AND sender_id = ?")) {
            ps.setLong(1, messageId);
            ps.setLong(2, senderId);
            return ps.executeUpdate() > 0;
        }
    }

    public void deleteForUser(long messageId, long userId) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT OR IGNORE INTO deleted_messages(user_id, message_id) VALUES(?,?)")) {
            ps.setLong(1, userId);
            ps.setLong(2, messageId);
            ps.executeUpdate();
        }
    }

    public Map<String, List<Long>> setReaction(long messageId, long userId, String reactionType) throws SQLException {
        try (Connection c = database.getConnection()) {
            String existing = null;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT reaction_type FROM message_reactions WHERE message_id = ? AND user_id = ?")) {
                ps.setLong(1, messageId);
                ps.setLong(2, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) existing = rs.getString(1);
                }
            }
            if (existing != null && existing.equals(reactionType)) {
                try (PreparedStatement ps = c.prepareStatement(
                        "DELETE FROM message_reactions WHERE message_id = ? AND user_id = ?")) {
                    ps.setLong(1, messageId);
                    ps.setLong(2, userId);
                    ps.executeUpdate();
                }
            } else {
                try (PreparedStatement ps = c.prepareStatement("""
                        INSERT INTO message_reactions(message_id, user_id, reaction_type) VALUES(?,?,?)
                        ON CONFLICT(message_id, user_id) DO UPDATE SET reaction_type = excluded.reaction_type
                        """)) {
                    ps.setLong(1, messageId);
                    ps.setLong(2, userId);
                    ps.setString(3, reactionType);
                    ps.executeUpdate();
                }
            }
            return reactions(c, messageId);
        }
    }

    public Map<String, List<Long>> reactions(long messageId) throws SQLException {
        try (Connection c = database.getConnection()) {
            return reactions(c, messageId);
        }
    }

    private Map<String, List<Long>> reactions(Connection c, long messageId) throws SQLException {
        Map<String, List<Long>> result = new LinkedHashMap<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT reaction_type, user_id FROM message_reactions WHERE message_id = ? ORDER BY id")) {
            ps.setLong(1, messageId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.computeIfAbsent(rs.getString(1), key -> new ArrayList<>()).add(rs.getLong(2));
                }
            }
        }
        return result;
    }

    public void markRead(long conversationId, long userId, long messageId) throws SQLException {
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

    public int countAll() throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM messages");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    public long conversationOf(long messageId) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT conversation_id FROM messages WHERE id = ?")) {
            ps.setLong(1, messageId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        }
    }

    public AttachmentInfo attachmentInfo(long attachmentId) throws SQLException {
        String sql = """
                SELECT a.*, m.conversation_id FROM attachments a
                JOIN messages m ON m.id = a.message_id WHERE a.id = ?
                """;
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, attachmentId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                Attachment attachment = new Attachment();
                attachment.id = rs.getLong("id");
                attachment.messageId = rs.getLong("message_id");
                attachment.fileName = rs.getString("file_name");
                attachment.filePath = rs.getString("file_path");
                attachment.fileSize = rs.getLong("file_size");
                attachment.mimeType = rs.getString("mime_type");
                attachment.durationSec = rs.getInt("duration_sec");
                return new AttachmentInfo(attachment, rs.getLong("conversation_id"));
            }
        }
    }

    private Message map(ResultSet rs) throws SQLException {
        Message message = new Message();
        message.id = rs.getLong("id");
        message.conversationId = rs.getLong("conversation_id");
        message.senderId = rs.getLong("sender_id");
        message.senderName = rs.getString("sender_name");
        message.senderAvatar = rs.getString("sender_avatar");
        message.msgType = rs.getString("msg_type");
        message.content = rs.getString("content");
        long reply = rs.getLong("reply_to_msg_id");
        message.replyToId = rs.wasNull() ? null : reply;
        message.recalled = rs.getInt("is_recalled") == 1;
        message.createdAt = rs.getString("created_at");
        return message;
    }

    private void hydrate(Connection c, Message message) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT * FROM attachments WHERE message_id = ?")) {
            ps.setLong(1, message.id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Attachment attachment = new Attachment();
                    attachment.id = rs.getLong("id");
                    attachment.messageId = message.id;
                    attachment.fileName = rs.getString("file_name");
                    attachment.filePath = rs.getString("file_path");
                    attachment.fileSize = rs.getLong("file_size");
                    attachment.mimeType = rs.getString("mime_type");
                    attachment.durationSec = rs.getInt("duration_sec");
                    message.attachments.add(attachment);
                }
            }
        }
        message.reactions = reactions(c, message.id);
        if (message.replyToId != null) {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT content, msg_type, is_recalled FROM messages WHERE id = ?")) {
                ps.setLong(1, message.replyToId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        if (rs.getInt("is_recalled") == 1) message.replyPreview = "Tin nhắn đã được thu hồi";
                        else if (!"TEXT".equals(rs.getString("msg_type"))) {
                            message.replyPreview = labelForType(rs.getString("msg_type"));
                        } else {
                            String text = rs.getString("content");
                            if (text == null) text = "";
                            message.replyPreview = text.length() > 80 ? text.substring(0, 80) + "…" : text;
                        }
                    }
                }
            }
        }
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT u.* FROM conversation_members cm JOIN users u ON u.id = cm.user_id
                WHERE cm.conversation_id = ? AND cm.user_id <> ? AND cm.last_read_message_id >= ?
                """)) {
            ps.setLong(1, message.conversationId);
            ps.setLong(2, message.senderId);
            ps.setLong(3, message.id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    User user = new User();
                    user.id = rs.getLong("id");
                    user.username = rs.getString("username");
                    user.displayName = rs.getString("display_name");
                    user.avatarPath = rs.getString("avatar_path");
                    user.status = rs.getString("status");
                    AvatarDataUtil.attach(user);
                    message.readBy.add(user);
                }
            }
        }
        message.delivered = !message.readBy.isEmpty();
    }

    private String labelForType(String type) {
        return switch (type) {
            case "IMAGE" -> "[Hình ảnh]";
            case "FILE" -> "[Tệp tin]";
            case "VOICE" -> "[Tin nhắn thoại]";
            case "STICKER" -> "[Nhãn dán]";
            default -> "[Tin nhắn]";
        };
    }

    public record AttachmentInfo(Attachment attachment, long conversationId) {
    }
}
