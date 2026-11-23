package com.chatapp.client.network;

import com.chatapp.common.protocol.Packet;

import java.io.File;

public interface PacketListener {
    void onPacket(Packet packet);

    void onDisconnected(Throwable cause);

    default void onDownloadComplete(long attachmentId, String transferId, File file, boolean saveToDownloads) {
    }

    default void onDownloadProgress(long attachmentId, long received, long total) {
    }
}
