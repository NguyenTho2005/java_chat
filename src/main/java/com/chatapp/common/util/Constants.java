package com.chatapp.common.util;

import java.nio.file.Path;
import java.nio.file.Paths;

public final class Constants {
    public static final String APP_NAME = "ZaloChat";
    public static final String APP_VERSION = "1.0.0";
    public static final int DEFAULT_PORT = 8888;
    public static final int CHUNK_SIZE = 32 * 1024;
    public static final long MAX_FILE_SIZE = 25L * 1024 * 1024;
    public static final int HEARTBEAT_INTERVAL_SECONDS = 10;
    public static final int HEARTBEAT_TIMEOUT_SECONDS = 35;
    public static final int HISTORY_PAGE_SIZE = 100;
    public static final String STICKER_PATH = "/stickers/";

    private Constants() {
    }

    public static Path dataDirectory() {
        return Paths.get(System.getProperty("chatapp.data.dir", "data")).toAbsolutePath().normalize();
    }

    public static Path databasePath() {
        return dataDirectory().resolve("chatroom.db");
    }

    public static Path serverStorage() {
        return Paths.get(System.getProperty("chatapp.storage.dir", "server_storage"))
                .toAbsolutePath().normalize();
    }

    public static Path fileStorage() {
        return serverStorage().resolve("files");
    }

    public static Path avatarStorage() {
        return serverStorage().resolve("avatars");
    }

    public static Path tempStorage() {
        return serverStorage().resolve("tmp");
    }

    public static Path downloadDirectory() {
        return Paths.get(System.getProperty("user.home"), "Downloads", "ZaloChat");
    }
}
