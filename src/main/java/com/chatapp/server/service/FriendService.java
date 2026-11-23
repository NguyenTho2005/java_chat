package com.chatapp.server.service;

import com.chatapp.common.model.FriendRequest;
import com.chatapp.common.model.User;
import com.chatapp.common.protocol.Packet;
import com.chatapp.common.protocol.PacketType;
import com.chatapp.common.util.AvatarDataUtil;
import com.chatapp.server.core.ClientHandler;
import com.chatapp.server.core.ConnectionManager;
import com.chatapp.server.dao.FriendDAO;
import com.chatapp.server.dao.UserDAO;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class FriendService {
    private final FriendDAO friendDAO;
    private final UserDAO userDAO;
    private final ConnectionManager connections;

    public FriendService(FriendDAO friendDAO, UserDAO userDAO, ConnectionManager connections) {
        this.friendDAO = friendDAO;
        this.userDAO = userDAO;
        this.connections = connections;
    }

    public List<User> search(User current, String query) throws ServiceException {
        if (query == null || query.trim().length() < 1) return List.of();
        try {
            List<User> users = userDAO.search(query, current.id);
            for (User user : users) {
                user.relationStatus = friendDAO.relation(current.id, user.id);
                user.pendingRequestId = friendDAO.pendingRequestId(current.id, user.id);
                AvatarDataUtil.attach(user);
            }
            return users;
        } catch (SQLException e) {
            throw new ServiceException("Không thể tìm kiếm người dùng", e);
        }
    }

    /**
     * All users currently connected to the server, with the relationship of each
     * user towards {@code current}. Used by the "Hoạt động" view so that people
     * can discover each other without knowing an exact username.
     */
    public List<User> onlineUsers(User current) throws ServiceException {
        try {
            List<User> result = new ArrayList<>();
            for (ClientHandler handler : connections.authenticatedSnapshot()) {
                User online = handler.getUser();
                if (online == null || online.id == current.id) continue;
                User user = new User(online.id, online.username, online.displayName);
                user.avatarPath = online.avatarPath;
                user.avatarData = online.avatarData;
                user.bio = online.bio;
                user.status = online.status;
                user.lastSeen = online.lastSeen;
                user.relationStatus = friendDAO.relation(current.id, user.id);
                user.pendingRequestId = friendDAO.pendingRequestId(current.id, user.id);
                AvatarDataUtil.attach(user);
                result.add(user);
            }
            result.sort(Comparator.comparing((User user) -> !"FRIENDS".equals(user.relationStatus))
                    .thenComparing(user -> user.displayName == null ? "" : user.displayName,
                            String.CASE_INSENSITIVE_ORDER));
            return result;
        } catch (SQLException e) {
            throw new ServiceException("Không thể lấy danh sách người đang hoạt động", e);
        }
    }

    public void sendRequest(User current, long targetUserId) throws ServiceException {
        if (current.id == targetUserId) throw new ServiceException("Bạn không thể kết bạn với chính mình");
        try {
            User target = userDAO.findById(targetUserId)
                    .orElseThrow(() -> new ServiceException("Người dùng không tồn tại"));
            if (!friendDAO.sendRequest(current.id, targetUserId)) {
                throw new ServiceException("Đã có lời mời kết bạn hoặc hai bạn đã là bạn bè");
            }
            notifyData(current.id);
            notifyData(target.id);
        } catch (SQLException e) {
            throw new ServiceException("Không thể gửi lời mời kết bạn", e);
        }
    }

    public void respond(User current, long requestId, boolean accept) throws ServiceException {
        try {
            FriendDAO.Friendship friendship = friendDAO.findById(requestId);
            if (friendship == null) throw new ServiceException("Lời mời không tồn tại");
            if (!friendDAO.respond(requestId, current.id, accept)) {
                throw new ServiceException("Bạn không có quyền xử lý lời mời này");
            }
            long otherId = friendship.user1() == current.id ? friendship.user2() : friendship.user1();
            notifyData(current.id);
            notifyData(otherId);
        } catch (SQLException e) {
            throw new ServiceException("Không thể xử lý lời mời kết bạn", e);
        }
    }

    public Packet dataPacket(long userId) throws SQLException {
        List<User> friends = friendDAO.listFriends(userId);
        for (User user : friends) AvatarDataUtil.attach(user);
        List<FriendRequest> incoming = friendDAO.incoming(userId);
        for (FriendRequest request : incoming) AvatarDataUtil.attach(request);
        return Packet.of(PacketType.FRIEND_DATA)
                .put("friends", friends)
                .put("incoming", incoming)
                .put("outgoing", friendDAO.outgoing(userId));
    }

    public void notifyData(long userId) throws SQLException {
        connections.sendToUser(userId, dataPacket(userId));
    }

    public List<FriendRequest> incoming(long userId) throws SQLException {
        List<FriendRequest> requests = friendDAO.incoming(userId);
        for (FriendRequest request : requests) AvatarDataUtil.attach(request);
        return requests;
    }

    public List<FriendRequest> outgoing(long userId) throws SQLException {
        return friendDAO.outgoing(userId);
    }

    public List<User> friends(long userId) throws SQLException {
        List<User> friends = friendDAO.listFriends(userId);
        for (User user : friends) AvatarDataUtil.attach(user);
        return friends;
    }

    public void broadcastStatus(User user) {
        try {
            List<Long> friendIds = friendDAO.listFriendIds(user.id);
            connections.sendToUsers(friendIds, Packet.of(PacketType.USER_STATUS_CHANGED)
                    .put("userId", user.id)
                    .put("status", user.status)
                    .put("lastSeen", user.lastSeen));
        } catch (SQLException ignored) {
        }
    }
}
