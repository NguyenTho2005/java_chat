package com.chatapp.server.service;

import com.chatapp.common.model.Attachment;
import com.chatapp.common.model.Conversation;
import com.chatapp.common.model.Message;
import com.chatapp.common.model.User;
import com.chatapp.common.protocol.Packet;
import com.chatapp.common.protocol.PacketType;
import com.chatapp.common.util.Constants;
import com.chatapp.common.util.DateTimeUtils;
import com.chatapp.common.util.AvatarDataUtil;
import com.chatapp.server.core.ConnectionManager;
import com.chatapp.server.dao.ConversationDAO;
import com.chatapp.server.dao.FriendDAO;
import com.chatapp.server.dao.MessageDAO;
import com.chatapp.server.dao.UserDAO;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ChatService {
    private static final Set<String> MESSAGE_TYPES = Set.of("TEXT", "IMAGE", "FILE", "VOICE", "STICKER", "SYSTEM");
    private static final Set<String> REACTIONS = Set.of("LIKE", "LOVE", "HAHA", "WOW", "SAD", "ANGRY");

    private final ConversationDAO conversationDAO;
    private final MessageDAO messageDAO;
    private final UserDAO userDAO;
    private final FriendDAO friendDAO;
    private final ConnectionManager connections;

    public ChatService(ConversationDAO conversationDAO, MessageDAO messageDAO, UserDAO userDAO,
                       FriendDAO friendDAO, ConnectionManager connections) {
        this.conversationDAO = conversationDAO;
        this.messageDAO = messageDAO;
        this.userDAO = userDAO;
        this.friendDAO = friendDAO;
        this.connections = connections;
    }

    public List<Conversation> listConversations(long userId) throws ServiceException {
        try {
            List<Conversation> result = new ArrayList<>();
            for (Conversation conversation : conversationDAO.listForUser(userId)) {
                result.add(buildConversation(conversation, userId));
            }
            result.sort(Comparator.comparing((Conversation c) ->
                    c.lastMessage == null ? DateTimeUtils.parseSql(c.createdAt)
                            : DateTimeUtils.parseSql(c.lastMessage.createdAt)).reversed());
            return result;
        } catch (SQLException e) {
            throw new ServiceException("Không thể tải danh sách hội thoại", e);
        }
    }

    public Conversation buildConversation(Conversation conversation, long viewerId) throws SQLException {
        conversation.members = conversationDAO.members(conversation.id);
        conversation.adminIds = conversationDAO.adminIds(conversation.id);
        for (User member : conversation.members) AvatarDataUtil.attach(member);
        if (!conversation.isGroup()) {
            User other = conversation.members.stream()
                    .filter(user -> user.id != viewerId).findFirst().orElse(null);
            if (other != null) {
                conversation.otherUserId = other.id;
                conversation.otherDisplayName = other.displayName;
                conversation.otherAvatar = other.avatarPath;
                conversation.otherAvatarData = other.avatarData;
                conversation.otherStatus = other.status;
            }
        }
        conversation.lastMessage = messageDAO.latest(conversation.id, viewerId);
        conversation.unreadCount = messageDAO.unreadCount(conversation.id, viewerId);
        conversation.pinned = false;
        return conversation;
    }

    public Packet conversationPacket(Conversation conversation, long viewerId) throws SQLException {
        return Packet.of(PacketType.CONVERSATION_NEW)
                .put("conversation", buildConversation(conversation, viewerId));
    }

    public void broadcastConversation(long conversationId) throws SQLException {
        Conversation conversation = conversationDAO.findById(conversationId).orElse(null);
        if (conversation == null) return;
        for (Long memberId : conversationDAO.memberIds(conversationId)) {
            connections.sendToUser(memberId, conversationPacket(conversation, memberId));
        }
    }

    public Conversation createPrivate(User current, long otherUserId) throws ServiceException {
        if (current.id == otherUserId) throw new ServiceException("Không thể tạo hội thoại với chính mình");
        try {
            if (!friendDAO.areFriends(current.id, otherUserId)) {
                throw new ServiceException("Hai bạn cần là bạn bè trước khi trò chuyện");
            }
            Conversation existing = conversationDAO.findPrivate(current.id, otherUserId).orElse(null);
            if (existing != null) return buildConversation(existing, current.id);
            Conversation created = conversationDAO.create("PRIVATE", null, current.id,
                    List.of(current.id, otherUserId));
            Conversation result = buildConversation(created, current.id);
            broadcastConversation(created.id);
            return result;
        } catch (SQLException e) {
            throw new ServiceException("Không thể tạo hội thoại", e);
        }
    }

    public Conversation createGroup(User creator, String name, List<Long> requestedMembers) throws ServiceException {
        if (name == null || name.isBlank()) throw new ServiceException("Vui lòng nhập tên nhóm");
        if (name.trim().length() > 80) throw new ServiceException("Tên nhóm tối đa 80 ký tự");
        Set<Long> members = new HashSet<>();
        if (requestedMembers != null) {
            for (Long id : requestedMembers) if (id != null && id != creator.id) members.add(id);
        }
        if (members.size() < 2) throw new ServiceException("Nhóm cần ít nhất 2 thành viên khác");
        try {
            for (Long memberId : members) {
                if (!friendDAO.areFriends(creator.id, memberId)) {
                    throw new ServiceException("Chỉ có thể thêm bạn bè vào nhóm");
                }
                if (userDAO.findById(memberId).isEmpty()) {
                    throw new ServiceException("Một thành viên không tồn tại");
                }
            }
            List<Long> all = new ArrayList<>(members);
            all.add(creator.id);
            Conversation conversation = conversationDAO.create("GROUP", name.trim(), creator.id, all);
            sendSystemMessage(conversation.id, creator, creator.displayName + " đã tạo nhóm “" + name.trim() + "”");
            broadcastConversation(conversation.id);
            return buildConversation(conversation, creator.id);
        } catch (SQLException e) {
            throw new ServiceException("Không thể tạo nhóm", e);
        }
    }

    public Message sendMessage(User sender, long conversationId, String msgType, String content,
                               Long replyToId, Attachment attachment) throws ServiceException {
        try {
            requireMember(conversationId, sender.id);
            String type = msgType == null ? "TEXT" : msgType.toUpperCase();
            if (!MESSAGE_TYPES.contains(type) || "SYSTEM".equals(type)) {
                throw new ServiceException("Loại tin nhắn không hợp lệ");
            }
            if ("TEXT".equals(type) && (content == null || content.isBlank())) {
                throw new ServiceException("Nội dung tin nhắn không được để trống");
            }
            if (content != null && content.length() > 10_000) {
                throw new ServiceException("Tin nhắn quá dài");
            }
            if (replyToId != null && replyToId > 0) {
                long replyConversation = messageDAO.conversationOf(replyToId);
                if (replyConversation != conversationId) throw new ServiceException("Tin nhắn trả lời không hợp lệ");
            }
            Message message = messageDAO.save(conversationId, sender.id, type,
                    content == null ? "" : content, replyToId, attachment);
            broadcastMessage(message, sender.id);
            return message;
        } catch (SQLException e) {
            throw new ServiceException("Không thể gửi tin nhắn", e);
        }
    }

    public void broadcastMessage(Message message, long senderId) throws SQLException {
        List<Long> memberIds = conversationDAO.memberIds(message.conversationId);
        for (Long memberId : memberIds) {
            connections.sendToUser(memberId, Packet.of(PacketType.MESSAGE_NEW)
                    .put("message", message)
                    .put("conversationId", message.conversationId));
        }
        for (Long memberId : memberIds) {
            if (memberId != senderId && connections.isOnline(memberId)) {
                connections.sendToUser(senderId, Packet.of(PacketType.MESSAGE_DELIVERED)
                        .put("messageId", message.id)
                        .put("conversationId", message.conversationId)
                        .put("userId", memberId));
            }
        }
    }

    public void sendSystemMessage(long conversationId, User actor, String content) throws SQLException {
        Message message = messageDAO.save(conversationId, actor.id, "SYSTEM", content, null, null);
        broadcastMessage(message, actor.id);
    }

    public List<Message> history(User user, long conversationId, long beforeId, int limit) throws ServiceException {
        try {
            requireMember(conversationId, user.id);
            return messageDAO.history(conversationId, user.id, beforeId,
                    limit <= 0 ? Constants.HISTORY_PAGE_SIZE : Math.min(limit, 200));
        } catch (SQLException e) {
            throw new ServiceException("Không thể tải tin nhắn", e);
        }
    }

    public void recall(User user, long messageId) throws ServiceException {
        try {
            long conversationId = messageDAO.conversationOf(messageId);
            if (conversationId == 0) throw new ServiceException("Tin nhắn không tồn tại");
            requireMember(conversationId, user.id);
            if (!messageDAO.recall(messageId, user.id)) {
                throw new ServiceException("Chỉ người gửi mới có thể thu hồi tin nhắn");
            }
            Packet packet = Packet.of(PacketType.MESSAGE_UPDATED)
                    .put("messageId", messageId)
                    .put("conversationId", conversationId)
                    .put("recalled", true);
            broadcastToMembers(conversationId, packet);
        } catch (SQLException e) {
            throw new ServiceException("Không thể thu hồi tin nhắn", e);
        }
    }

    public void deleteForMe(User user, long messageId) throws ServiceException {
        try {
            long conversationId = messageDAO.conversationOf(messageId);
            if (conversationId == 0) throw new ServiceException("Tin nhắn không tồn tại");
            requireMember(conversationId, user.id);
            messageDAO.deleteForUser(messageId, user.id);
            connections.sendToUser(user.id, Packet.of(PacketType.MESSAGE_DELETE)
                    .put("messageId", messageId)
                    .put("conversationId", conversationId));
        } catch (SQLException e) {
            throw new ServiceException("Không thể xóa tin nhắn", e);
        }
    }

    public void react(User user, long messageId, String reactionType) throws ServiceException {
        if (!REACTIONS.contains(reactionType)) throw new ServiceException("Cảm xúc không hợp lệ");
        try {
            long conversationId = messageDAO.conversationOf(messageId);
            if (conversationId == 0) throw new ServiceException("Tin nhắn không tồn tại");
            requireMember(conversationId, user.id);
            var reactions = messageDAO.setReaction(messageId, user.id, reactionType);
            broadcastToMembers(conversationId, Packet.of(PacketType.REACTION_UPDATED)
                    .put("messageId", messageId)
                    .put("conversationId", conversationId)
                    .put("reactions", reactions));
        } catch (SQLException e) {
            throw new ServiceException("Không thể thả cảm xúc", e);
        }
    }

    public void typing(User user, long conversationId, boolean typing) throws ServiceException {
        try {
            requireMember(conversationId, user.id);
            for (Long memberId : conversationDAO.memberIds(conversationId)) {
                if (memberId != user.id) {
                    connections.sendToUser(memberId, Packet.of(PacketType.TYPING)
                            .put("conversationId", conversationId)
                            .put("userId", user.id)
                            .put("userName", user.displayName)
                            .put("typing", typing));
                }
            }
        } catch (SQLException e) {
            throw new ServiceException("Không thể gửi trạng thái đang nhập", e);
        }
    }

    public void readReceipt(User user, long conversationId, long messageId) throws ServiceException {
        try {
            requireMember(conversationId, user.id);
            messageDAO.markRead(conversationId, user.id, messageId);
            Packet packet = Packet.of(PacketType.READ_RECEIPT)
                    .put("conversationId", conversationId)
                    .put("messageId", messageId)
                    .put("userId", user.id)
                    .put("userName", user.displayName)
                    .put("userAvatar", user.avatarPath);
            broadcastToMembers(conversationId, packet);
        } catch (SQLException e) {
            throw new ServiceException("Không thể cập nhật trạng thái đã xem", e);
        }
    }

    public Message forward(User user, long messageId, long targetConversationId) throws ServiceException {
        try {
            long sourceConversation = messageDAO.conversationOf(messageId);
            if (sourceConversation == 0) throw new ServiceException("Tin nhắn không tồn tại");
            requireMember(sourceConversation, user.id);
            requireMember(targetConversationId, user.id);
            Message source = messageDAO.findById(messageId)
                    .orElseThrow(() -> new ServiceException("Tin nhắn không tồn tại"));
            if (source.recalled) throw new ServiceException("Không thể chuyển tiếp tin nhắn đã thu hồi");
            Attachment sourceAttachment = source.firstAttachment();
            Attachment copy = null;
            if (sourceAttachment != null) {
                copy = new Attachment();
                copy.fileName = sourceAttachment.fileName;
                copy.filePath = sourceAttachment.filePath;
                copy.fileSize = sourceAttachment.fileSize;
                copy.mimeType = sourceAttachment.mimeType;
                copy.durationSec = sourceAttachment.durationSec;
            }
            Message forwarded = messageDAO.save(targetConversationId, user.id, source.msgType,
                    source.content, null, copy);
            broadcastMessage(forwarded, user.id);
            return forwarded;
        } catch (SQLException e) {
            throw new ServiceException("Không thể chuyển tiếp tin nhắn", e);
        }
    }

    public void updateGroup(User actor, long conversationId, String action, String value,
                            List<Long> memberIds, long targetUserId) throws ServiceException {
        try {
            Conversation conversation = conversationDAO.findById(conversationId)
                    .orElseThrow(() -> new ServiceException("Nhóm không tồn tại"));
            if (!conversation.isGroup()) throw new ServiceException("Hội thoại này không phải nhóm");
            requireMember(conversationId, actor.id);
            boolean admin = conversationDAO.isAdmin(conversationId, actor.id);
            switch (action) {
                case "RENAME" -> {
                    if (!admin) throw new ServiceException("Chỉ quản trị viên mới có thể đổi tên nhóm");
                    if (value == null || value.isBlank() || value.length() > 80) {
                        throw new ServiceException("Tên nhóm không hợp lệ");
                    }
                    conversationDAO.updateName(conversationId, value.trim());
                    sendSystemMessage(conversationId, actor,
                            actor.displayName + " đã đổi tên nhóm thành “" + value.trim() + "”");
                    broadcastConversation(conversationId);
                }
                case "ADD" -> {
                    if (!admin) throw new ServiceException("Chỉ quản trị viên mới có thể thêm thành viên");
                    if (memberIds == null || memberIds.isEmpty()) throw new ServiceException("Chưa chọn thành viên");
                    List<Long> added = new ArrayList<>();
                    for (Long id : memberIds) {
                        if (id != null && !conversationDAO.isMember(conversationId, id)
                                && userDAO.findById(id).isPresent()) {
                            added.add(id);
                        }
                    }
                    if (added.isEmpty()) throw new ServiceException("Không có thành viên hợp lệ để thêm");
                    conversationDAO.addMembers(conversationId, added);
                    for (Long id : added) {
                        User member = userDAO.findById(id).orElse(null);
                        if (member != null) {
                            sendSystemMessage(conversationId, actor,
                                    actor.displayName + " đã thêm " + member.displayName + " vào nhóm");
                        }
                    }
                    broadcastConversation(conversationId);
                }
                case "KICK" -> {
                    if (!admin) throw new ServiceException("Chỉ quản trị viên mới có thể xóa thành viên");
                    if (targetUserId == actor.id) throw new ServiceException("Hãy dùng chức năng rời nhóm");
                    if (!conversationDAO.isMember(conversationId, targetUserId)) {
                        throw new ServiceException("Thành viên không tồn tại trong nhóm");
                    }
                    User target = userDAO.findById(targetUserId).orElse(null);
                    conversationDAO.removeMember(conversationId, targetUserId);
                    connections.sendToUser(targetUserId, Packet.of(PacketType.GROUP_UPDATED)
                            .put("conversationId", conversationId)
                            .put("removed", true)
                            .put("reason", "Bạn đã bị xóa khỏi nhóm"));
                    if (target != null) {
                        sendSystemMessage(conversationId, actor,
                                actor.displayName + " đã xóa " + target.displayName + " khỏi nhóm");
                    }
                    broadcastConversation(conversationId);
                }
                case "LEAVE" -> {
                    if (conversationDAO.isAdmin(conversationId, actor.id)) {
                        List<Long> remaining = conversationDAO.memberIds(conversationId);
                        remaining.remove(actor.id);
                        if (!remaining.isEmpty()) promoteAdmin(conversationId, remaining.get(0));
                    }
                    conversationDAO.removeMember(conversationId, actor.id);
                    connections.sendToUser(actor.id, Packet.of(PacketType.GROUP_UPDATED)
                            .put("conversationId", conversationId)
                            .put("removed", true)
                            .put("reason", "Bạn đã rời khỏi nhóm"));
                    sendSystemMessage(conversationId, actor, actor.displayName + " đã rời khỏi nhóm");
                    broadcastConversation(conversationId);
                    conversationDAO.deleteIfEmpty(conversationId);
                }
                default -> throw new ServiceException("Thao tác nhóm không hợp lệ");
            }
        } catch (SQLException e) {
            throw new ServiceException("Không thể cập nhật nhóm", e);
        }
    }

    private void promoteAdmin(long conversationId, long userId) throws SQLException {
        conversationDAO.promoteAdmin(conversationId, userId);
    }

    public void broadcastToMembers(long conversationId, Packet packet) throws SQLException {
        for (Long memberId : conversationDAO.memberIds(conversationId)) {
            connections.sendToUser(memberId, packet);
        }
    }

    public void requireMember(long conversationId, long userId) throws SQLException, ServiceException {
        if (!conversationDAO.isMember(conversationId, userId)) {
            throw new ServiceException("Bạn không thuộc hội thoại này");
        }
    }
}
