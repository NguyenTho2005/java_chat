package com.chatapp.server.service;

import com.chatapp.common.model.User;
import com.chatapp.common.protocol.Packet;
import com.chatapp.common.protocol.PacketType;
import com.chatapp.common.util.AvatarDataUtil;
import com.chatapp.server.core.ConnectionManager;
import com.chatapp.server.dao.FriendDAO;
import com.chatapp.server.dao.UserDAO;
import org.mindrot.jbcrypt.BCrypt;

import java.sql.SQLException;
import java.util.List;

public class AuthService {
    private final UserDAO userDAO;
    private final FriendDAO friendDAO;
    private final ConnectionManager connections;

    public AuthService(UserDAO userDAO, FriendDAO friendDAO, ConnectionManager connections) {
        this.userDAO = userDAO;
        this.friendDAO = friendDAO;
        this.connections = connections;
    }

    public User register(String username, String password, String displayName) throws ServiceException {
        String normalized = username == null ? "" : username.trim();
        if (!normalized.matches("[a-zA-Z0-9_.]{3,32}")) {
            throw new ServiceException("Tên đăng nhập phải từ 3-32 ký tự, chỉ gồm chữ, số, dấu chấm hoặc gạch dưới");
        }
        if (password == null || password.length() < 6) {
            throw new ServiceException("Mật khẩu phải có ít nhất 6 ký tự");
        }
        String name = displayName == null || displayName.isBlank() ? normalized : displayName.trim();
        if (name.length() > 50) throw new ServiceException("Tên hiển thị tối đa 50 ký tự");
        try {
            if (userDAO.findByUsername(normalized).isPresent()) {
                throw new ServiceException("Tên đăng nhập đã tồn tại");
            }
            return userDAO.create(normalized, BCrypt.hashpw(password, BCrypt.gensalt(12)), name);
        } catch (SQLException e) {
            throw new ServiceException("Không thể tạo tài khoản: " + e.getMessage(), e);
        }
    }

    public User login(String username, String password) throws ServiceException {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            throw new ServiceException("Vui lòng nhập tên đăng nhập và mật khẩu");
        }
        try {
            User user = userDAO.findByUsername(username.trim())
                    .orElseThrow(() -> new ServiceException("Tài khoản không tồn tại"));
            if (!BCrypt.checkpw(password, user.passwordHash)) {
                throw new ServiceException("Sai mật khẩu");
            }
            if (connections.isOnline(user.id)) {
                throw new ServiceException("Tài khoản đang được đăng nhập ở nơi khác");
            }
            return user;
        } catch (SQLException e) {
            throw new ServiceException("Lỗi đăng nhập: " + e.getMessage(), e);
        }
    }

    public void markOnline(User user) throws ServiceException {
        try {
            userDAO.updateStatus(user.id, "ONLINE");
            user.status = "ONLINE";
            broadcastStatus(user);
        } catch (SQLException e) {
            throw new ServiceException("Không thể cập nhật trạng thái", e);
        }
    }

    public void goOffline(User user) {
        if (user == null) return;
        try {
            userDAO.updateStatus(user.id, "OFFLINE");
            user.status = "OFFLINE";
            broadcastStatus(user);
        } catch (SQLException ignored) {
        }
    }

    public User updateProfile(User user, String displayName, String bio, String status) throws ServiceException {
        if (displayName == null || displayName.isBlank()) throw new ServiceException("Tên hiển thị không được để trống");
        if (displayName.length() > 50) throw new ServiceException("Tên hiển thị tối đa 50 ký tự");
        if (bio != null && bio.length() > 180) throw new ServiceException("Tiểu sử tối đa 180 ký tự");
        String safeStatus = "BUSY".equals(status) ? "BUSY" : "ONLINE";
        try {
            userDAO.updateProfile(user.id, displayName.trim(), bio == null ? "" : bio.trim(), safeStatus,
                    user.avatarPath);
            User updated = userDAO.findById(user.id).orElseThrow();
            user.displayName = updated.displayName;
            user.bio = updated.bio;
            user.status = updated.status;
            user.avatarPath = updated.avatarPath;
            broadcastProfile(updated);
            return updated;
        } catch (SQLException e) {
            throw new ServiceException("Không thể cập nhật hồ sơ", e);
        }
    }

    public void broadcastStatus(User user) {
        try {
            List<Long> friendIds = friendDAO.listFriendIds(user.id);
            Packet packet = Packet.of(PacketType.USER_STATUS_CHANGED)
                    .put("userId", user.id)
                    .put("status", user.status)
                    .put("lastSeen", user.lastSeen);
            connections.sendToUsers(friendIds, packet);
        } catch (SQLException ignored) {
        }
    }

    public void broadcastProfile(User user) {
        AvatarDataUtil.attach(user);
        connections.broadcast(Packet.of(PacketType.PROFILE_UPDATED).put("user", user));
    }
}
