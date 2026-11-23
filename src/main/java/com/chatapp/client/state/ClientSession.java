package com.chatapp.client.state;

import com.chatapp.common.model.Conversation;
import com.chatapp.common.model.FriendRequest;
import com.chatapp.common.model.Message;
import com.chatapp.common.model.User;
import com.chatapp.common.util.DateTimeUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

public class ClientSession {
    private User currentUser;
    private final Map<Long, Conversation> conversations = new LinkedHashMap<>();
    private final Map<Long, List<Message>> messages = new LinkedHashMap<>();
    private final Map<Long, User> contacts = new LinkedHashMap<>();
    private final Map<Long, FriendRequest> incoming = new LinkedHashMap<>();
    private final Map<Long, FriendRequest> outgoing = new LinkedHashMap<>();
    private final Map<Long, User> onlineUsers = new LinkedHashMap<>();
    private final Set<Long> friendIds = new HashSet<>();
    private final Map<Long, Map<Long, Long>> typing = new LinkedHashMap<>();
    private final Map<Long, Map<Long, User>> readReceipts = new LinkedHashMap<>();
    private final Map<Long, Set<Long>> delivered = new LinkedHashMap<>();
    private long activeConversationId;

    public User getCurrentUser() {
        return currentUser;
    }

    public void setCurrentUser(User currentUser) {
        this.currentUser = currentUser;
        if (currentUser != null) contacts.put(currentUser.id, currentUser);
    }

    public void setInitial(List<User> friends, List<FriendRequest> incomingRequests,
                           List<FriendRequest> outgoingRequests, List<Conversation> initialConversations) {
        contacts.clear();
        if (currentUser != null) contacts.put(currentUser.id, currentUser);
        friendIds.clear();
        if (friends != null) for (User user : friends) { user.relationStatus = "FRIENDS"; contacts.put(user.id, user); friendIds.add(user.id); }
        setRequests(incomingRequests, outgoingRequests);
        conversations.clear();
        if (initialConversations != null) {
            for (Conversation conversation : initialConversations) upsertConversation(conversation);
        }
    }

    public void setFriendData(List<User> friends, List<FriendRequest> incomingRequests,
                              List<FriendRequest> outgoingRequests) {
        if (friends != null) {
            friendIds.clear();
            for (User user : friends) {
                user.relationStatus = "FRIENDS";
                contacts.put(user.id, user);
                friendIds.add(user.id);
            }
        }
        setRequests(incomingRequests, outgoingRequests);
        syncOnlineRelations();
    }

    private void setRequests(List<FriendRequest> incomingRequests, List<FriendRequest> outgoingRequests) {
        incoming.clear();
        outgoing.clear();
        if (incomingRequests != null) for (FriendRequest request : incomingRequests) incoming.put(request.id, request);
        if (outgoingRequests != null) for (FriendRequest request : outgoingRequests) outgoing.put(request.id, request);
    }

    public void upsertConversation(Conversation conversation) {
        if (conversation == null) return;
        Conversation existing = conversations.get(conversation.id);
        if (existing != null) {
            if (conversation.lastMessage == null) conversation.lastMessage = existing.lastMessage;
            if (conversation.members == null || conversation.members.isEmpty()) conversation.members = existing.members;
        }
        if (conversation.members == null) conversation.members = new ArrayList<>();
        if (conversation.adminIds == null) conversation.adminIds = new ArrayList<>();
        if (conversation.id == activeConversationId) conversation.unreadCount = 0;
        conversations.put(conversation.id, conversation);
        if (conversation.members != null) {
            for (User user : conversation.members) contacts.put(user.id, user);
        }
        sortConversations();
    }

    public void removeConversation(long conversationId) {
        conversations.remove(conversationId);
        messages.remove(conversationId);
        typing.remove(conversationId);
        if (activeConversationId == conversationId) activeConversationId = 0;
    }

    public void sortConversations() {
        List<Conversation> list = new ArrayList<>(conversations.values());
        list.sort(Comparator.comparing((Conversation c) -> c.pinned).reversed()
                .thenComparing(c -> c.lastMessage == null ? DateTimeUtils.parseSql(c.createdAt)
                        : DateTimeUtils.parseSql(c.lastMessage.createdAt), Comparator.reverseOrder()));
        conversations.clear();
        for (Conversation conversation : list) conversations.put(conversation.id, conversation);
    }

    public List<Conversation> getConversations() {
        return new ArrayList<>(conversations.values());
    }

    public Conversation getConversation(long id) {
        return conversations.get(id);
    }

    public void setHistory(long conversationId, List<Message> history, boolean replace) {
        List<Message> target = messages.computeIfAbsent(conversationId, key -> new ArrayList<>());
        if (replace) target.clear();
        Set<Long> ids = new HashSet<>();
        for (Message message : target) ids.add(message.id);
        if (history != null) {
            for (Message message : history) if (ids.add(message.id)) target.add(message);
        }
        target.sort(Comparator.comparingLong(m -> m.id));
        if (replace) {
            Conversation conversation = conversations.get(conversationId);
            if (conversation != null) {
                conversation.lastMessage = target.isEmpty() ? null : target.get(target.size() - 1);
            }
        }
    }

    public List<Message> getMessages(long conversationId) {
        return new ArrayList<>(messages.getOrDefault(conversationId, List.of()));
    }

    public Message addMessage(Message message) {
        if (message == null) return null;
        List<Message> list = messages.computeIfAbsent(message.conversationId, key -> new ArrayList<>());
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id == message.id) {
                list.set(i, message);
                Conversation conversation = conversations.get(message.conversationId);
                if (conversation != null && !list.isEmpty()) {
                    conversation.lastMessage = list.get(list.size() - 1);
                }
                return message;
            }
        }
        list.add(message);
        list.sort(Comparator.comparingLong(m -> m.id));
        Conversation conversation = conversations.get(message.conversationId);
        if (conversation != null) {
            conversation.lastMessage = message;
            if (message.conversationId != activeConversationId && currentUser != null
                    && message.senderId != currentUser.id) {
                conversation.unreadCount++;
            } else if (message.conversationId == activeConversationId) {
                conversation.unreadCount = 0;
            }
            sortConversations();
        }
        return message;
    }

    public void recallMessage(long messageId) {
        for (Map.Entry<Long, List<Message>> entry : messages.entrySet()) {
            for (Message message : entry.getValue()) {
                if (message.id == messageId) {
                    message.recalled = true;
                    message.content = "";
                    message.attachments.clear();
                    Conversation conversation = conversations.get(entry.getKey());
                    if (conversation != null && conversation.lastMessage != null
                            && conversation.lastMessage.id == messageId) {
                        conversation.lastMessage = message;
                    }
                    return;
                }
            }
        }
    }

    public void deleteMessage(long messageId) {
        for (Map.Entry<Long, List<Message>> entry : messages.entrySet()) {
            List<Message> list = entry.getValue();
            if (list.removeIf(message -> message.id == messageId)) {
                Conversation conversation = conversations.get(entry.getKey());
                if (conversation != null && conversation.lastMessage != null
                        && conversation.lastMessage.id == messageId) {
                    conversation.lastMessage = list.isEmpty() ? null : list.get(list.size() - 1);
                }
                return;
            }
        }
    }

    public void updateReactions(long messageId, Map<String, List<Long>> reactions) {
        for (List<Message> list : messages.values()) {
            for (Message message : list) {
                if (message.id == messageId) {
                    message.reactions = reactions;
                    return;
                }
            }
        }
    }

    public void addReadReceipt(long messageId, User user) {
        if (user == null) return;
        readReceipts.computeIfAbsent(messageId, key -> new LinkedHashMap<>()).put(user.id, user);
        delivered.computeIfAbsent(messageId, key -> new HashSet<>()).add(user.id);
        for (List<Message> list : messages.values()) {
            for (Message message : list) {
                if (message.id == messageId) {
                    if (message.readBy.stream().noneMatch(u -> u.id == user.id)) message.readBy.add(user);
                    message.delivered = true;
                    return;
                }
            }
        }
    }

    public void markDelivered(long messageId, long userId) {
        delivered.computeIfAbsent(messageId, key -> new HashSet<>()).add(userId);
        for (List<Message> list : messages.values()) {
            for (Message message : list) {
                if (message.id == messageId) {
                    message.delivered = true;
                    return;
                }
            }
        }
    }

    public boolean isDelivered(long messageId) {
        return !delivered.getOrDefault(messageId, Set.of()).isEmpty();
    }

    public List<User> readers(long messageId) {
        return new ArrayList<>(readReceipts.getOrDefault(messageId, Map.of()).values());
    }

    public void setTyping(long conversationId, long userId, String userName, boolean active) {
        Map<Long, Long> map = typing.computeIfAbsent(conversationId, key -> new LinkedHashMap<>());
        if (active) map.put(userId, System.currentTimeMillis() + 4000);
        else map.remove(userId);
    }

    public String typingText(long conversationId) {
        Map<Long, Long> map = typing.get(conversationId);
        if (map == null) return "";
        long now = System.currentTimeMillis();
        map.entrySet().removeIf(entry -> entry.getValue() < now);
        if (map.isEmpty()) return "";
        List<String> names = new ArrayList<>();
        for (Long userId : map.keySet()) {
            User user = contacts.get(userId);
            names.add(user == null ? "Ai đó" : user.displayName);
        }
        return String.join(", ", names) + " đang soạn tin...";
    }

    public List<User> getFriends() {
        if (currentUser == null) return List.of();
        return contacts.values().stream().filter(u -> u.id != currentUser.id && friendIds.contains(u.id))
                .sorted(Comparator.comparing((User u) -> !u.isOnline())
                        .thenComparing(u -> u.displayName == null ? "" : u.displayName))
                .toList();
    }

    public List<User> getContacts() {
        return new ArrayList<>(contacts.values());
    }

    /**
     * Replaces the "Hoạt động" list with users that are currently connected.
     * Friend status is propagated to the contact cache so the friend list and
     * chat headers stay in sync.
     */
    public void setOnlineUsers(List<User> users) {
        onlineUsers.clear();
        if (users == null) return;
        for (User user : users) {
            onlineUsers.put(user.id, user);
            if (friendIds.contains(user.id)) {
                User contact = contacts.get(user.id);
                if (contact != null) {
                    contact.status = user.status;
                    contact.lastSeen = user.lastSeen;
                }
            }
        }
        syncOnlineRelations();
    }

    /**
     * Keeps relation badges in the "Hoạt động" list consistent right after a
     * friend request is sent or accepted, without waiting for the next poll.
     */
    private void syncOnlineRelations() {
        for (User user : onlineUsers.values()) {
            if (friendIds.contains(user.id)) {
                user.relationStatus = "FRIENDS";
                user.pendingRequestId = 0;
                continue;
            }
            FriendRequest outgoingRequest = outgoing.values().stream()
                    .filter(request -> request.targetId == user.id).findFirst().orElse(null);
            if (outgoingRequest != null) {
                user.relationStatus = "OUTGOING";
                user.pendingRequestId = 0;
                continue;
            }
            FriendRequest incomingRequest = incoming.values().stream()
                    .filter(request -> request.requesterId == user.id).findFirst().orElse(null);
            if (incomingRequest != null) {
                user.relationStatus = "INCOMING";
                user.pendingRequestId = incomingRequest.id;
            } else {
                user.relationStatus = "NONE";
                user.pendingRequestId = 0;
            }
        }
    }

    public List<User> getOnlineUsers() {
        return new ArrayList<>(onlineUsers.values());
    }

    public int onlineFriendCount() {
        return (int) getFriends().stream().filter(User::isOnline).count();
    }

    public User findUser(long userId) {
        return contacts.get(userId);
    }

    public List<FriendRequest> getIncomingRequests() {
        return new ArrayList<>(incoming.values());
    }

    public List<FriendRequest> getOutgoingRequests() {
        return new ArrayList<>(outgoing.values());
    }

    public void setActiveConversationId(long id) {
        activeConversationId = id;
        Conversation conversation = conversations.get(id);
        if (conversation != null) conversation.unreadCount = 0;
    }

    public long getActiveConversationId() {
        return activeConversationId;
    }

    public int totalUnread() {
        return conversations.values().stream().mapToInt(c -> c.unreadCount).sum();
    }

    public void updateProfile(User user) {
        if (user == null) return;
        if (currentUser != null && user.id == currentUser.id) currentUser = user;
        contacts.put(user.id, user);
        User online = onlineUsers.get(user.id);
        if (online != null) {
            online.displayName = user.displayName;
            online.avatarPath = user.avatarPath;
            online.avatarData = user.avatarData;
            online.bio = user.bio;
            online.status = user.status;
        }
        for (Conversation conversation : conversations.values()) {
            if (conversation.otherUserId == user.id) {
                conversation.otherDisplayName = user.displayName;
                conversation.otherAvatar = user.avatarPath;
                conversation.otherStatus = user.status;
            }
            for (User member : conversation.members) {
                if (member.id == user.id) {
                    member.displayName = user.displayName;
                    member.avatarPath = user.avatarPath;
                    member.status = user.status;
                    member.bio = user.bio;
                }
            }
        }
        for (List<Message> list : messages.values()) {
            for (Message message : list) {
                if (message.senderId == user.id) {
                    message.senderName = user.displayName;
                    message.senderAvatar = user.avatarPath;
                }
            }
        }
    }

    public void updateStatus(long userId, String status, String lastSeen) {
        User user = contacts.get(userId);
        if (user != null) {
            user.status = status;
            user.lastSeen = lastSeen;
        }
        User online = onlineUsers.get(userId);
        if (online != null) {
            online.status = status;
            online.lastSeen = lastSeen;
            if (!online.isOnline()) onlineUsers.remove(userId);
        }
        for (Conversation conversation : conversations.values()) {
            if (conversation.otherUserId == userId) conversation.otherStatus = status;
            for (User member : conversation.members) {
                if (member.id == userId) member.status = status;
            }
        }
    }
}
