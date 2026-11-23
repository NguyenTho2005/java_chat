package com.chatapp.common.model;

public class FriendRequest {
    public long id;
    public long requesterId;
    public String requesterName;
    public String requesterUsername;
    public String requesterAvatar;
    public String requesterAvatarData;
    public long targetId;
    public String targetName;
    public String status;
    public String createdAt;

    public FriendRequest() {
    }
}
