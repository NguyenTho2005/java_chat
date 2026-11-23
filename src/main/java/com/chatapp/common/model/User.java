package com.chatapp.common.model;

public class User {
    public long id;
    public String username;
    public transient String passwordHash;
    public String displayName;
    public String avatarPath;
    public String avatarData;
    public String bio = "";
    public String status = "OFFLINE";
    public String lastSeen;
    public String createdAt;
    public String relationStatus = "NONE";
    public long pendingRequestId;

    public User() {
    }

    public User(long id, String username, String displayName) {
        this.id = id;
        this.username = username;
        this.displayName = displayName;
    }

    public boolean isOnline() {
        return "ONLINE".equals(status) || "BUSY".equals(status);
    }

    @Override
    public String toString() {
        return displayName == null ? username : displayName;
    }
}
