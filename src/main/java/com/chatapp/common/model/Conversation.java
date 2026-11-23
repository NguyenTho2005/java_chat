package com.chatapp.common.model;

import java.util.ArrayList;
import java.util.List;

public class Conversation {
    public long id;
    public String type = "PRIVATE";
    public String name;
    public String avatarPath;
    public long creatorId;
    public String createdAt;
    public List<User> members = new ArrayList<>();
    public List<Long> adminIds = new ArrayList<>();
    public Message lastMessage;
    public int unreadCount;
    public boolean pinned;
    public long otherUserId;
    public String otherDisplayName;
    public String otherAvatar;
    public String otherAvatarData;
    public String otherStatus;

    public Conversation() {
    }

    public boolean isGroup() {
        return "GROUP".equals(type);
    }

    public String displayName() {
        return isGroup() ? (name == null ? "Nhóm chat" : name) : (otherDisplayName == null ? "Người dùng" : otherDisplayName);
    }

    public String displayAvatar() {
        return isGroup() ? avatarPath : otherAvatar;
    }

    public String statusText() {
        if (isGroup()) return members.size() + " thành viên";
        if ("ONLINE".equals(otherStatus)) return "Trực tuyến";
        if ("BUSY".equals(otherStatus)) return "Đang bận";
        return "Ngoại tuyến";
    }

    public boolean hasMember(long userId) {
        return members.stream().anyMatch(u -> u.id == userId);
    }

    public User member(long userId) {
        return members.stream().filter(u -> u.id == userId).findFirst().orElse(null);
    }
}
