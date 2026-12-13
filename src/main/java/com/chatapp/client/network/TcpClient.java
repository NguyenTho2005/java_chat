package com.chatapp.client.network;

import com.chatapp.common.model.Attachment;
import com.chatapp.common.protocol.Frame;
import com.chatapp.common.protocol.FrameType;
import com.chatapp.common.protocol.FramingUtils;
import com.chatapp.common.protocol.Packet;
import com.chatapp.common.protocol.PacketType;
import com.chatapp.common.util.Constants;
import com.chatapp.common.util.FileUtils;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public class TcpClient {
    private volatile Socket socket;
    private volatile DataInputStream input;
    private volatile OutboundSenderQueue sender;
    private volatile PacketListener listener;
    private volatile boolean running;
    private volatile boolean manualClose;
    private volatile long lastPong = System.currentTimeMillis();
    private final AtomicBoolean disconnectNotified = new AtomicBoolean(false);
    private final ScheduledExecutorService heartbeat = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "client-heartbeat");
        thread.setDaemon(true);
        return thread;
    });
    private final ExecutorService uploadExecutor = Executors.newCachedThreadPool(r -> {
        Thread thread = new Thread(r, "client-upload");
        thread.setDaemon(true);
        return thread;
    });
    private final Map<String, UploadCallback> uploadCallbacks = new ConcurrentHashMap<>();
    private final Map<String, DownloadTransfer> downloads = new ConcurrentHashMap<>();
    private final Map<Long, File> cachedFiles = new ConcurrentHashMap<>();

    public void connect(String host, int port, PacketListener packetListener) throws IOException {
        this.listener = packetListener;
        Socket newSocket = new Socket();
        newSocket.connect(new InetSocketAddress(host, port), 5000);
        newSocket.setTcpNoDelay(true);
        newSocket.setKeepAlive(true);
        newSocket.setSoTimeout(60_000);
        socket = newSocket;
        input = new DataInputStream(new BufferedInputStream(newSocket.getInputStream()));
        DataOutputStream output = new DataOutputStream(new BufferedOutputStream(newSocket.getOutputStream()));
        sender = new OutboundSenderQueue(output);
        sender.setErrorHandler(error -> disconnect(error));
        sender.start();
        running = true;
        manualClose = false;
        lastPong = System.currentTimeMillis();
        Thread reader = new Thread(this::readLoop, "client-reader");
        reader.setDaemon(true);
        reader.start();
        heartbeat.scheduleAtFixedRate(this::heartbeatTick, Constants.HEARTBEAT_INTERVAL_SECONDS,
                Constants.HEARTBEAT_INTERVAL_SECONDS, TimeUnit.SECONDS);
    }

    private void readLoop() {
        try {
            while (running) {
                Frame frame = FramingUtils.readFrame(input);
                if (frame.type() == FrameType.JSON) {
                    Packet packet = FramingUtils.readJson(frame);
                    if (packet.getType() == PacketType.PONG) {
                        lastPong = System.currentTimeMillis();
                        continue;
                    }
                    if (packet.getType() == PacketType.FILE_PROGRESS) {
                        UploadCallback callback = uploadCallbacks.get(packet.getString("transferId"));
                        if (callback != null) {
                            if (packet.getBoolean("failed")) {
                                uploadCallbacks.remove(packet.getString("transferId"));
                                callback.onError(packet.getString("message", "Không thể gửi tệp"));
                            } else if (packet.getBoolean("complete")) {
                                uploadCallbacks.remove(packet.getString("transferId"));
                                callback.onComplete();
                            } else {
                                callback.onProgress(packet.getLong("received"), packet.getLong("total"));
                            }
                        }
                    }
                    handleDownloadPacket(packet);
                    PacketListener current = listener;
                    if (current != null) current.onPacket(packet);
                } else if (frame.type() == FrameType.BINARY) {
                    handleBinary(FramingUtils.decodeBinary(frame));
                }
            }
        } catch (SocketTimeoutException e) {
            disconnect(new IOException("Máy chủ không phản hồi (timeout)", e));
        } catch (Exception e) {
            if (running) disconnect(e);
        }
    }

    private void heartbeatTick() {
        if (!running) return;
        long now = System.currentTimeMillis();
        if (now - lastPong > Constants.HEARTBEAT_TIMEOUT_SECONDS * 1000L) {
            disconnect(new IOException("Mất kết nối với máy chủ (heartbeat timeout)"));
            return;
        }
        send(Packet.of(PacketType.PING));
    }

    public void send(Packet packet) {
        OutboundSenderQueue queue = sender;
        if (queue != null) queue.sendJson(packet);
    }

    public void sendBinary(Map<String, Object> metadata, byte[] data) {
        OutboundSenderQueue queue = sender;
        if (queue != null) queue.sendBinary(metadata, data);
    }

    public void setListener(PacketListener listener) {
        this.listener = listener;
    }

    public PacketListener getListener() {
        return listener;
    }

    public boolean isConnected() {
        return running && socket != null && !socket.isClosed();
    }

    public String getHost() {
        return socket == null || socket.getInetAddress() == null ? "" : socket.getInetAddress().getHostAddress();
    }

    public int getPort() {
        return socket == null ? 0 : socket.getPort();
    }

    public void uploadFile(File file, String purpose, long conversationId, String msgType,
                           Long replyToId, int durationSec, String caption, UploadCallback callback) {
        uploadExecutor.submit(() -> {
            String transferId = UUID.randomUUID().toString();
            uploadCallbacks.put(transferId, callback);
            try {
                if (file == null || !file.exists()) throw new IOException("Tệp không tồn tại");
                long size = file.length();
                if (size <= 0 || size > Constants.MAX_FILE_SIZE) throw new IOException("Tệp phải có dung lượng tối đa 25 MB");
                if ("AVATAR".equals(purpose) && size > 2L * 1024 * 1024) {
                    throw new IOException("Ảnh đại diện tối đa 2 MB");
                }
                String mime = FileUtils.mimeType(file.toPath(), "application/octet-stream");
                send(Packet.of(PacketType.FILE_START)
                        .put("transferId", transferId)
                        .put("fileName", file.getName())
                        .put("fileSize", size)
                        .put("mimeType", mime)
                        .put("purpose", purpose)
                        .put("conversationId", conversationId)
                        .put("msgType", msgType)
                        .put("replyToId", replyToId == null ? 0 : replyToId)
                        .put("durationSec", durationSec)
                        .put("caption", caption == null ? "" : caption));
                byte[] buffer = new byte[Constants.CHUNK_SIZE];
                long offset = 0;
                try (FileInputStream in = new FileInputStream(file)) {
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        if (read == 0) continue;
                        byte[] chunk = new byte[read];
                        System.arraycopy(buffer, 0, chunk, 0, read);
                        sendBinary(Map.of("transferId", transferId, "offset", offset), chunk);
                        offset += read;
                        callback.onProgress(offset, size);
                    }
                }
                send(Packet.of(PacketType.FILE_END).put("transferId", transferId));
            } catch (Exception e) {
                uploadCallbacks.remove(transferId);
                callback.onError(e.getMessage() == null ? "Không thể gửi tệp" : e.getMessage());
            }
        });
    }

    public void downloadAttachment(Attachment attachment, boolean saveToDownloads, DownloadCallback callback) {
        if (attachment == null) return;
        File cached = cachedFiles.get(attachment.id);
        if (cached != null && cached.exists()) {
            try {
                if (saveToDownloads) {
                    File target = copyToDownloads(cached, attachment.fileName);
                    callback.onComplete(target);
                    PacketListener current = listener;
                    if (current != null) {
                        current.onDownloadComplete(attachment.id, "cache", target, true);
                    }
                } else {
                    callback.onComplete(cached);
                }
            } catch (IOException e) {
                callback.onError("Không thể lưu tệp: " + e.getMessage());
            }
            return;
        }
        String transferId = UUID.randomUUID().toString();
        downloads.put(transferId, new DownloadTransfer(transferId, attachment, saveToDownloads, callback, null, 0));
        send(Packet.of(PacketType.FILE_DOWNLOAD)
                .put("attachmentId", attachment.id)
                .put("transferId", transferId));
    }

    public File getCachedFile(long attachmentId) {
        File file = cachedFiles.get(attachmentId);
        return file != null && file.exists() ? file : null;
    }

    private void handleDownloadPacket(Packet packet) {
        if (packet.getType() == PacketType.FILE_DOWNLOAD_START) {
            String transferId = packet.getString("transferId");
            DownloadTransfer transfer = downloads.get(transferId);
            if (transfer == null) return;
            transfer.total = packet.getLong("fileSize");
            try {
                Path tempDir = Path.of(System.getProperty("user.home"), ".zalochat", "tmp");
                Files.createDirectories(tempDir);
                transfer.temp = tempDir.resolve(transferId + ".part");
                transfer.output = Files.newOutputStream(transfer.temp);
            } catch (IOException e) {
                failDownload(transfer, "Không thể tạo tệp tải xuống");
            }
        } else if (packet.getType() == PacketType.FILE_DOWNLOAD_END) {
            DownloadTransfer transfer = downloads.remove(packet.getString("transferId"));
            if (transfer == null) return;
            try {
                if (transfer.output != null) transfer.output.close();
                if (transfer.temp == null) throw new IOException("Thiếu dữ liệu tệp");
                File target;
                if (transfer.saveToDownloads) {
                    target = copyToDownloads(transfer.temp.toFile(), transfer.attachment.fileName);
                    Files.deleteIfExists(transfer.temp);
                } else {
                    Path cacheDir = Path.of(System.getProperty("user.home"), ".zalochat", "cache");
                    Files.createDirectories(cacheDir);
                    target = cacheDir.resolve(transfer.attachment.id + "_"
                            + FileUtils.safeFileName(transfer.attachment.fileName)).toFile();
                    Files.move(transfer.temp, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
                }
                cachedFiles.put(transfer.attachment.id, target);
                transfer.callback.onComplete(target);
                PacketListener current = listener;
                if (current != null) {
                    current.onDownloadComplete(transfer.attachment.id, transfer.transferId, target,
                            transfer.saveToDownloads);
                }
            } catch (IOException e) {
                failDownload(transfer, "Không thể hoàn tất tải tệp");
            }
        }
    }

    private void handleBinary(FramingUtils.BinaryPayload binary) {
        String transferId = binary.getString("transferId");
        DownloadTransfer transfer = downloads.get(transferId);
        if (transfer == null || transfer.output == null) return;
        try {
            transfer.output.write(binary.data());
            transfer.received += binary.data().length;
            transfer.callback.onProgress(transfer.received, transfer.total);
            PacketListener current = listener;
            if (current != null) {
                current.onDownloadProgress(transfer.attachment.id, transfer.received, transfer.total);
            }
        } catch (IOException e) {
            downloads.remove(transferId);
            failDownload(transfer, "Lỗi ghi tệp tải xuống");
        }
    }

    private void failDownload(DownloadTransfer transfer, String message) {
        try {
            if (transfer.output != null) transfer.output.close();
        } catch (IOException ignored) {
        }
        if (transfer.temp != null) {
            try {
                Files.deleteIfExists(transfer.temp);
            } catch (IOException ignored) {
            }
        }
        transfer.callback.onError(message);
    }

    private File copyToDownloads(File source, String fileName) throws IOException {
        Path directory = Constants.downloadDirectory();
        Files.createDirectories(directory);
        Path target = directory.resolve(FileUtils.safeFileName(fileName));
        if (Files.exists(target)) {
            String name = FileUtils.safeFileName(fileName);
            int dot = name.lastIndexOf('.');
            String base = dot > 0 ? name.substring(0, dot) : name;
            String ext = dot > 0 ? name.substring(dot) : "";
            target = directory.resolve(base + "_" + System.currentTimeMillis() + ext);
        }
        Files.copy(source.toPath(), target, StandardCopyOption.REPLACE_EXISTING);
        return target.toFile();
    }

    private void disconnect(Throwable cause) {
        if (!running) return;
        running = false;
        OutboundSenderQueue queue = sender;
        if (queue != null) queue.close();
        try {
            if (socket != null) socket.close();
        } catch (IOException ignored) {
        }
        heartbeat.shutdownNow();
        uploadExecutor.shutdownNow();
        if (!uploadCallbacks.isEmpty()) {
            var pendingUploads = new java.util.ArrayList<>(uploadCallbacks.values());
            uploadCallbacks.clear();
            if (!manualClose) {
                for (UploadCallback callback : pendingUploads) {
                    callback.onError("Mất kết nối khi gửi tệp");
                }
            }
        }
        if (!manualClose && disconnectNotified.compareAndSet(false, true)) {
            PacketListener current = listener;
            if (current != null) current.onDisconnected(cause);
        }
    }

    public void close() {
        manualClose = true;
        disconnect(new IOException("Đã ngắt kết nối"));
    }

    public interface UploadCallback {
        void onProgress(long sent, long total);

        void onComplete();

        void onError(String message);
    }

    public interface DownloadCallback {
        void onProgress(long received, long total);

        void onComplete(File file);

        void onError(String message);
    }

    private static class DownloadTransfer {
        final String transferId;
        final Attachment attachment;
        final boolean saveToDownloads;
        final DownloadCallback callback;
        Path temp;
        OutputStream output;
        long total;
        long received;

        DownloadTransfer(String transferId, Attachment attachment, boolean saveToDownloads,
                         DownloadCallback callback, Path temp, long total) {
            this.transferId = transferId;
            this.attachment = attachment;
            this.saveToDownloads = saveToDownloads;
            this.callback = callback;
            this.temp = temp;
            this.total = total;
        }
    }
}
