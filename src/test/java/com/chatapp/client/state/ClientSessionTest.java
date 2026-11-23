package com.chatapp.client.state;

import com.chatapp.common.model.Conversation;
import com.chatapp.common.model.FriendRequest;
import com.chatapp.common.model.Message;
import com.chatapp.common.model.User;
import com.chatapp.common.util.DateTimeUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientSessionTest {

    private ClientSession session;
    private User currentUser;
    private User friend;

    @BeforeEach
    void setUp() {
        session = new ClientSession();
        currentUser = new User(1, "anhnv", "Nguyễn Văn Ánh");
        currentUser.status = "ONLINE";
        session.setCurrentUser(currentUser);

        friend = new User(2, "binhtr", "Trần Thị Bình");
        friend.status = "OFFLINE";
    }

    @Test
    void initialDataPopulatesFriendsConversationsAndRequests() {
        FriendRequest incoming = request(10, friend.id, currentUser.id);
        FriendRequest outgoing = request(11, currentUser.id, friend.id);

        Conversation conversation = privateConversation(100, friend.id, "Trần Thị Bình", "2026-11-20 09:00:00");
        conversation.unreadCount = 3;

        session.setInitial(List.of(friend), List.of(incoming), List.of(outgoing), List.of(conversation));

        assertEquals(1, session.getFriends().size());
        assertEquals(friend.id, session.getFriends().get(0).id);
        assertEquals(1, session.getIncomingRequests().size());
        assertEquals(1, session.getOutgoingRequests().size());
        assertEquals(1, session.getConversations().size());
        assertEquals(3, session.totalUnread());
        assertNotNull(session.getConversation(100));
    }

    @Test
    void friendsAreSortedOnlineFirstThenByName() {
        User offlineB = new User(3, "cuong", "An Bình");
        offlineB.status = "OFFLINE";
        User online = new User(4, "dung", "Vũ Dũng");
        online.status = "ONLINE";
        User busy = new User(5, "em", "Đỗ Em");
        busy.status = "BUSY";

        session.setFriendData(List.of(offlineB, online, busy), List.of(), List.of());
        List<User> friends = session.getFriends();

        assertEquals(3, friends.size());
        assertEquals("Vũ Dũng", friends.get(0).displayName);
        assertEquals("Đỗ Em", friends.get(1).displayName);
        assertEquals("An Bình", friends.get(2).displayName);
    }

    @Test
    void addMessageIncrementsUnreadOnlyForIncomingMessagesInInactiveConversation() {
        Conversation conversation = privateConversation(100, friend.id, "Trần Thị Bình", "2026-11-20 09:00:00");
        session.setInitial(List.of(friend), List.of(), List.of(), List.of(conversation));

        session.addMessage(message(1, 100, friend.id, "Tin nhắn đến"));
        assertEquals(1, session.getConversation(100).unreadCount);

        session.addMessage(message(2, 100, currentUser.id, "Tin nhắn của tôi"));
        assertEquals(1, session.getConversation(100).unreadCount);

        session.setActiveConversationId(100);
        session.addMessage(message(3, 100, friend.id, "Đang mở hội thoại"));
        assertEquals(0, session.getConversation(100).unreadCount);
        assertEquals(0, session.totalUnread());
    }

    @Test
    void addMessageUpdatesExistingMessageInsteadOfDuplicating() {
        Conversation conversation = privateConversation(100, friend.id, "Trần Thị Bình", "2026-11-20 09:00:00");
        session.setInitial(List.of(friend), List.of(), List.of(), List.of(conversation));

        Message original = message(5, 100, friend.id, "Nội dung gốc");
        session.addMessage(original);

        Message edited = message(5, 100, friend.id, "Nội dung đã sửa");
        session.addMessage(edited);

        assertEquals(1, session.getMessages(100).size());
        assertEquals("Nội dung đã sửa", session.getMessages(100).get(0).content);
        assertEquals("Nội dung đã sửa", session.getConversation(100).lastMessage.content);
    }

    @Test
    void historyMergeDeduplicatesAndKeepsAscendingOrder() {
        Conversation conversation = privateConversation(100, friend.id, "Trần Thị Bình", "2026-11-20 09:00:00");
        session.setInitial(List.of(friend), List.of(), List.of(), List.of(conversation));

        session.addMessage(message(5, 100, friend.id, "Năm"));
        session.addMessage(message(8, 100, friend.id, "Tám"));

        session.setHistory(100, List.of(
                message(1, 100, friend.id, "Một"),
                message(5, 100, friend.id, "Năm (bản cũ)"),
                message(6, 100, friend.id, "Sáu")), false);

        List<Message> merged = session.getMessages(100);
        assertEquals(List.of(1L, 5L, 6L, 8L), merged.stream().map(m -> m.id).toList());
        assertEquals("Năm", merged.get(1).content);

        session.setHistory(100, List.of(message(10, 100, friend.id, "Mười")), true);
        List<Message> replaced = session.getMessages(100);
        assertEquals(List.of(10L), replaced.stream().map(m -> m.id).toList());
        assertEquals(10L, session.getConversation(100).lastMessage.id);
    }

    @Test
    void reactionsRecallAndDeleteAreAppliedToCachedMessages() {
        Conversation conversation = privateConversation(100, friend.id, "Trần Thị Bình", "2026-11-20 09:00:00");
        session.setInitial(List.of(friend), List.of(), List.of(), List.of(conversation));

        Message message = message(7, 100, friend.id, "Có thể thu hồi");
        session.addMessage(message);

        Map<String, List<Long>> reactions = new LinkedHashMap<>();
        reactions.put("LOVE", List.of(friend.id));
        reactions.put("LIKE", List.of(currentUser.id));
        session.updateReactions(7, reactions);
        assertEquals(2, session.getMessages(100).get(0).reactionCount());
        assertEquals("LOVE", session.getMessages(100).get(0).reactionOf(friend.id));

        session.recallMessage(7);
        Message recalled = session.getMessages(100).get(0);
        assertTrue(recalled.recalled);
        assertEquals("", recalled.content);
        assertTrue(recalled.attachments.isEmpty());

        session.deleteMessage(7);
        assertTrue(session.getMessages(100).isEmpty());
    }

    @Test
    void readAndDeliveredReceiptsAreTrackedPerMessage() {
        Conversation conversation = privateConversation(100, friend.id, "Trần Thị Bình", "2026-11-20 09:00:00");
        session.setInitial(List.of(friend), List.of(), List.of(), List.of(conversation));

        Message message = message(9, 100, currentUser.id, "Đã gửi");
        session.addMessage(message);
        assertFalse(session.isDelivered(9));

        session.markDelivered(9, friend.id);
        assertTrue(session.isDelivered(9));
        assertTrue(session.getMessages(100).get(0).delivered);

        session.addReadReceipt(9, friend);
        assertTrue(session.isDelivered(9));
        assertEquals(1, session.readers(9).size());
        assertEquals(friend.id, session.readers(9).get(0).id);

        session.addReadReceipt(9, friend);
        assertEquals(1, session.readers(9).size());
        assertEquals(1, session.getMessages(100).get(0).readBy.size());
    }

    @Test
    void typingIndicatorShowsNamesAndCanBeCleared() {
        Conversation conversation = privateConversation(100, friend.id, "Trần Thị Bình", "2026-11-20 09:00:00");
        session.setInitial(List.of(friend), List.of(), List.of(), List.of(conversation));

        assertEquals("", session.typingText(100));
        session.setTyping(100, friend.id, friend.displayName, true);
        assertEquals("Trần Thị Bình đang soạn tin...", session.typingText(100));

        session.setTyping(100, friend.id, friend.displayName, false);
        assertEquals("", session.typingText(100));
    }

    @Test
    void profileUpdatePropagatesToContactsMembersAndMessages() {
        Conversation conversation = privateConversation(100, friend.id, "Trần Thị Bình", "2026-11-20 09:00:00");
        conversation.members = new ArrayList<>(List.of(currentUser, friend));
        session.setInitial(List.of(friend), List.of(), List.of(), List.of(conversation));
        session.addMessage(message(12, 100, friend.id, "Tin cũ"));

        User updated = new User(friend.id, friend.username, "Bình Trần");
        updated.status = "ONLINE";
        updated.avatarPath = "/avatars/binh.png";
        updated.bio = "Thích lập trình mạng";
        session.updateProfile(updated);

        assertEquals("Bình Trần", session.findUser(friend.id).displayName);
        assertEquals("Bình Trần", session.getConversation(100).otherDisplayName);
        assertEquals("ONLINE", session.getConversation(100).otherStatus);
        assertEquals("Bình Trần", session.getMessages(100).get(0).senderName);
        assertEquals("/avatars/binh.png", session.getMessages(100).get(0).senderAvatar);
    }

    @Test
    void onlineUsersAreTrackedAndSynchronisedWithFriendStatus() {
        session.setInitial(List.of(friend), List.of(), List.of(), List.of());

        User onlineFriend = new User(friend.id, friend.username, friend.displayName);
        onlineFriend.status = "ONLINE";
        onlineFriend.relationStatus = "FRIENDS";
        User stranger = new User(3, "cuongle", "Lê Quốc Cường");
        stranger.status = "ONLINE";
        stranger.relationStatus = "NONE";

        session.setOnlineUsers(List.of(onlineFriend, stranger));

        assertEquals(2, session.getOnlineUsers().size());
        assertTrue(session.findUser(friend.id).isOnline());
        assertEquals(1, session.onlineFriendCount());

        session.updateStatus(friend.id, "OFFLINE", "2026-11-22 10:00:00");
        assertFalse(session.findUser(friend.id).isOnline());
        assertEquals(0, session.onlineFriendCount());
        assertEquals(1, session.getOnlineUsers().size());
        assertEquals(stranger.id, session.getOnlineUsers().get(0).id);
    }

    @Test
    void onlineRelationsFollowFriendRequests() {
        session.setInitial(List.of(friend), List.of(), List.of(), List.of());
        User stranger = new User(3, "cuongle", "Lê Quốc Cường");
        stranger.status = "ONLINE";

        session.setOnlineUsers(List.of(stranger));
        assertEquals("NONE", session.getOnlineUsers().get(0).relationStatus);

        FriendRequest outgoing = request(11, currentUser.id, stranger.id);
        session.setFriendData(List.of(friend), List.of(), List.of(outgoing));
        assertEquals("OUTGOING", session.getOnlineUsers().get(0).relationStatus);

        FriendRequest incoming = request(12, stranger.id, currentUser.id);
        session.setFriendData(List.of(friend), List.of(incoming), List.of());
        assertEquals("INCOMING", session.getOnlineUsers().get(0).relationStatus);
        assertEquals(12, session.getOnlineUsers().get(0).pendingRequestId);

        session.setFriendData(List.of(friend, stranger), List.of(), List.of());
        assertEquals("FRIENDS", session.getOnlineUsers().get(0).relationStatus);
    }

    @Test
    void conversationsAreSortedByPinnedThenLatestActivity() {
        Conversation older = privateConversation(100, 2, "Bình", "2026-11-20 09:00:00");
        Conversation newer = privateConversation(101, 3, "Cường", "2026-11-21 09:00:00");
        Conversation pinned = privateConversation(102, 4, "Dũng", "2026-11-19 09:00:00");
        pinned.pinned = true;

        session.setInitial(List.of(), List.of(), List.of(), List.of(older, newer, pinned));
        List<Conversation> ordered = session.getConversations();

        assertEquals(102L, ordered.get(0).id);
        assertEquals(101L, ordered.get(1).id);
        assertEquals(100L, ordered.get(2).id);
    }

    @Test
    void removingConversationClearsMessagesTypingAndActiveSelection() {
        Conversation conversation = privateConversation(100, friend.id, "Trần Thị Bình", "2026-11-20 09:00:00");
        session.setInitial(List.of(friend), List.of(), List.of(), List.of(conversation));
        session.addMessage(message(1, 100, friend.id, "Xin chào"));
        session.setTyping(100, friend.id, friend.displayName, true);
        session.setActiveConversationId(100);

        session.removeConversation(100);

        assertNull(session.getConversation(100));
        assertTrue(session.getMessages(100).isEmpty());
        assertEquals("", session.typingText(100));
        assertEquals(0, session.getActiveConversationId());
    }

    private static FriendRequest request(long id, long requesterId, long targetId) {
        FriendRequest request = new FriendRequest();
        request.id = id;
        request.requesterId = requesterId;
        request.targetId = targetId;
        request.status = "PENDING";
        return request;
    }

    private static Conversation privateConversation(long id, long otherUserId, String otherName, String createdAt) {
        Conversation conversation = new Conversation();
        conversation.id = id;
        conversation.type = "PRIVATE";
        conversation.otherUserId = otherUserId;
        conversation.otherDisplayName = otherName;
        conversation.createdAt = createdAt;
        return conversation;
    }

    private static Message message(long id, long conversationId, long senderId, String content) {
        Message message = new Message();
        message.id = id;
        message.conversationId = conversationId;
        message.senderId = senderId;
        message.senderName = senderId == 1 ? "Nguyễn Văn Ánh" : "Trần Thị Bình";
        message.content = content;
        message.createdAt = DateTimeUtils.nowSql();
        return message;
    }
}
