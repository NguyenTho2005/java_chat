package com.chatapp.common.util;

import com.chatapp.common.model.FriendRequest;
import com.chatapp.common.model.User;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

/**
 * Embeds small avatars as base64 so clients on different machines can render
 * profile pictures even though file paths are server-local.
 */
public final class AvatarDataUtil {
    public static final long MAX_AVATAR_BYTES = 2L * 1024 * 1024;

    private AvatarDataUtil() {
    }

    public static void attach(User user) {
        if (user == null || user.avatarPath == null || user.avatarPath.isBlank()) return;
        try {
            Path path = Path.of(user.avatarPath);
            if (!Files.isRegularFile(path) || Files.size(path) > MAX_AVATAR_BYTES) return;
            String mime = FileUtils.mimeType(path, "image/png");
            user.avatarData = "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(Files.readAllBytes(path));
        } catch (Exception ignored) {
        }
    }

    public static void attach(FriendRequest request) {
        if (request == null || request.requesterAvatar == null) return;
        try {
            Path path = Path.of(request.requesterAvatar);
            if (!Files.isRegularFile(path) || Files.size(path) > MAX_AVATAR_BYTES) return;
            String mime = FileUtils.mimeType(path, "image/png");
            request.requesterAvatarData = "data:" + mime + ";base64,"
                    + Base64.getEncoder().encodeToString(Files.readAllBytes(path));
        } catch (Exception ignored) {
        }
    }
}
