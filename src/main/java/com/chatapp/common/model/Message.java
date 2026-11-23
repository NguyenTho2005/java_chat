package com.chatapp.common.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Message {
    public long id;
    public long conversationId;
    public long senderId;
    public String senderName;
    public String senderAvatar;
    public String msgType = "TEXT";
    public String content;
    public Long replyToId;
    public String replyPreview;
    public boolean recalled;
    public String createdAt;
    public List<Attachment> attachments = new ArrayList<>();
    public Map<String, List<Long>> reactions = new LinkedHashMap<>();
    public List<User> readBy = new ArrayList<>();
    public boolean delivered;

    public Message() {
    }

    public Attachment firstAttachment() {
        return attachments == null || attachments.isEmpty() ? null : attachments.get(0);
    }

    public boolean isOwnedBy(long userId) {
        return senderId == userId;
    }

    public int reactionCount() {
        if (reactions == null) return 0;
        return reactions.values().stream().mapToInt(List::size).sum();
    }

    public String reactionOf(long userId) {
        if (reactions == null) return null;
        for (Map.Entry<String, List<Long>> entry : reactions.entrySet()) {
            if (entry.getValue().contains(userId)) return entry.getKey();
        }
        return null;
    }
}
