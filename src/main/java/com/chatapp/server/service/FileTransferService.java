package com.chatapp.server.service;

import com.chatapp.common.model.Attachment;
import com.chatapp.common.model.User;
import com.chatapp.common.protocol.FramingUtils;
import com.chatapp.common.protocol.Packet;
import com.chatapp.common.protocol.PacketType;
import com.chatapp.common.util.Constants;
import com.chatapp.common.util.FileUtils;
import com.chatapp.server.core.ClientHandler;
import com.chatapp.server.dao.MessageDAO;
import com.chatapp.server.dao.UserDAO;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.SQLException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FileTransferService {
    private final ChatService chatService;
    private final AuthService authService;
    private final UserDAO userDAO;
    private final MessageDAO messageDAO;
    private final Map<String, UploadSession> uploads = new ConcurrentHashMap<>();
    private final ExecutorService downloadExecutor = Executors.newFixedThreadPool(3, r -> {
        Thread thread = new Thread(r, "file-downloader");
        thread.setDaemon(true);
        return thread;
    });

    public FileTransferService(ChatService chatService, AuthService authService, UserDAO userDAO,
                               MessageDAO messageDAO) {
        this.chatService = chatService;
        this.authService = authService;
        this.userDAO = userDAO;
        this.messageDAO = messageDAO;
    }

    public void handleStart(ClientHandler handler, Packet packet) throws ServiceException {
        if (!handler.isAuthenticated()) throw new ServiceException("Bạn chưa đăng nhập");
        String transferId = packet.getString("transferId");
        if (transferId == null || !transferId.matches("[A-Za-z0-9._-]{1,80}")) {
            throw new ServiceException("Mã truyền tệp không hợp lệ");
        }
        long size = packet.getLong("fileSize");
        if (size <= 0 || size > Constants.MAX_FILE_SIZE) {
            throw new ServiceException("Tệp phải có dung lượng từ 1 byte đến 25 MB");
        }
        String purpose = packet.getString("purpose", "CHAT").toUpperCase();
        String msgType = packet.getString("msgType", "FILE").toUpperCase();
        long conversationId = packet.getLong("conversationId");
        if ("AVATAR".equals(purpose) && size > 2L * 1024 * 1024) {
            throw new ServiceException("Ảnh đại diện tối đa 2 MB");
        }
        if ("CHAT".equals(purpose)) {
            try {
                chatService.requireMember(conversationId, handler.getUser().id);
            } catch (Exception e) {
                throw new ServiceException(e.getMessage(), e);
            }
            if (!msgType.equals("IMAGE") && !msgType.equals("FILE") && !msgType.equals("VOICE")) {
                throw new ServiceException("Loại tệp không hợp lệ");
            }
        } else if (!"AVATAR".equals(purpose)) {
            throw new ServiceException("Mục đích truyền tệp không hợp lệ");
        }
        if (uploads.containsKey(transferId)) throw new ServiceException("Mã truyền tệp đã tồn tại");
        try {
            FileUtils.ensureDirectories();
            Path temp = Constants.tempStorage().resolve(transferId + ".part");
            Files.deleteIfExists(temp);
            UploadSession session = new UploadSession(transferId, handler, temp,
                    FileUtils.safeFileName(packet.getString("fileName")),
                    size, packet.getString("mimeType", "application/octet-stream"), purpose,
                    conversationId, msgType, packet.getLong("replyToId", 0),
                    packet.getInt("durationSec"), packet.getString("caption", ""),
                    Files.newOutputStream(temp));
            uploads.put(transferId, session);
            handler.send(Packet.of(PacketType.FILE_PROGRESS)
                    .put("transferId", transferId).put("received", 0L).put("total", size)
                    .put("direction", "UPLOAD"));
            handler.getServer().log("FILE", "Bắt đầu nhận " + session.fileName + " ("
                    + FileUtils.formatSize(size) + ") từ " + handler.getUser().username);
        } catch (IOException e) {
            throw new ServiceException("Không thể tạo tệp tạm", e);
        }
    }

    public void handleChunk(ClientHandler handler, FramingUtils.BinaryPayload binary) {
        String transferId = binary.getString("transferId");
        UploadSession session = uploads.get(transferId);
        if (session == null || session.handler != handler) return;
        long offset = binary.getLong("offset");
        synchronized (session) {
            try {
                if (offset != session.received) {
                    throw new IOException("Sai thứ tự gói tin");
                }
                if (session.received + binary.data().length > session.size) {
                    throw new IOException("Tệp vượt quá dung lượng đã khai báo");
                }
                session.output.write(binary.data());
                session.received += binary.data().length;
                if (session.received / (Constants.CHUNK_SIZE * 10) > (session.lastProgress / (Constants.CHUNK_SIZE * 10))
                        || session.received == session.size) {
                    session.lastProgress = session.received;
                    handler.send(Packet.of(PacketType.FILE_PROGRESS)
                            .put("transferId", transferId)
                            .put("received", session.received)
                            .put("total", session.size)
                            .put("direction", "UPLOAD"));
                }
            } catch (IOException e) {
                fail(handler, session, "Lỗi nhận tệp: " + e.getMessage());
            }
        }
    }

    public void handleEnd(ClientHandler handler, Packet packet) throws ServiceException {
        String transferId = packet.getString("transferId");
        UploadSession session = uploads.remove(transferId);
        if (session == null || session.handler != handler) throw new ServiceException("Phiên truyền tệp không tồn tại");
        try {
            session.output.close();
            if (session.received != session.size) {
                Files.deleteIfExists(session.temp);
                throw new ServiceException("Tệp chưa được nhận đầy đủ");
            }
            if ("AVATAR".equals(session.purpose)) {
                Path target = Constants.avatarStorage().resolve(FileUtils.uniqueStorageName(session.fileName));
                Files.move(session.temp, target, StandardCopyOption.REPLACE_EXISTING);
                User user = handler.getUser();
                user.avatarPath = target.toString();
                userDAO.updateAvatar(user.id, user.avatarPath);
                User updated = userDAO.findById(user.id).orElse(user);
                handler.setUser(updated);
                authService.broadcastProfile(updated);
                handler.send(Packet.of(PacketType.PROFILE_UPDATED).put("user", updated));
                handler.send(Packet.of(PacketType.FILE_PROGRESS)
                        .put("transferId", transferId).put("received", session.size)
                        .put("total", session.size).put("direction", "UPLOAD")
                        .put("complete", true));
                handler.getServer().log("FILE", "Cập nhật ảnh đại diện cho " + user.username);
            } else {
                Path target = Constants.fileStorage().resolve(FileUtils.uniqueStorageName(session.fileName));
                Files.move(session.temp, target, StandardCopyOption.REPLACE_EXISTING);
                Attachment attachment = new Attachment();
                attachment.fileName = session.fileName;
                attachment.filePath = target.toString();
                attachment.fileSize = session.size;
                attachment.mimeType = session.mimeType;
                attachment.durationSec = session.durationSec;
                chatService.sendMessage(handler.getUser(), session.conversationId, session.msgType,
                        session.caption, session.replyToId > 0 ? session.replyToId : null, attachment);
                handler.send(Packet.of(PacketType.FILE_PROGRESS)
                        .put("transferId", transferId).put("received", session.size)
                        .put("total", session.size).put("direction", "UPLOAD")
                        .put("complete", true));
                handler.getServer().log("FILE", "Đã lưu " + session.fileName + " từ "
                        + handler.getUser().username);
            }
        } catch (ServiceException e) {
            cleanupFile(session.temp);
            throw e;
        } catch (SQLException e) {
            cleanupFile(session.temp);
            throw new ServiceException("Không thể cập nhật dữ liệu tệp", e);
        } catch (IOException e) {
            cleanupFile(session.temp);
            throw new ServiceException("Không thể hoàn tất tệp: " + e.getMessage(), e);
        }
    }

    public void handleDownload(ClientHandler handler, Packet packet) throws ServiceException {
        if (!handler.isAuthenticated()) throw new ServiceException("Bạn chưa đăng nhập");
        long attachmentId = packet.getLong("attachmentId");
        String transferId = packet.getString("transferId");
        if (transferId == null || transferId.isBlank()) transferId = UUID.randomUUID().toString();
        try {
            MessageDAO.AttachmentInfo info = messageDAO.attachmentInfo(attachmentId);
            if (info == null) throw new ServiceException("Tệp không tồn tại");
            chatService.requireMember(info.conversationId(), handler.getUser().id);
            Path path = Path.of(info.attachment().filePath);
            if (!Files.exists(path)) throw new ServiceException("Tệp không còn trên máy chủ");
            String finalTransferId = transferId;
            handler.send(Packet.of(PacketType.FILE_DOWNLOAD_START)
                    .put("transferId", finalTransferId)
                    .put("attachmentId", attachmentId)
                    .put("fileName", info.attachment().fileName)
                    .put("fileSize", info.attachment().fileSize)
                    .put("mimeType", info.attachment().mimeType)
                    .put("durationSec", info.attachment().durationSec));
            downloadExecutor.submit(() -> streamDownload(handler, path, finalTransferId, info.attachment()));
        } catch (SQLException e) {
            throw new ServiceException("Không thể tải tệp", e);
        }
    }

    private void streamDownload(ClientHandler handler, Path path, String transferId, Attachment attachment) {
        try (var input = Files.newInputStream(path)) {
            byte[] buffer = new byte[Constants.CHUNK_SIZE];
            long offset = 0;
            int read;
            while ((read = input.read(buffer)) != -1) {
                if (read == 0) continue;
                byte[] chunk = new byte[read];
                System.arraycopy(buffer, 0, chunk, 0, read);
                handler.sendBinary(Map.of("transferId", transferId, "offset", offset,
                        "attachmentId", attachment.id), chunk);
                offset += read;
            }
            handler.send(Packet.of(PacketType.FILE_DOWNLOAD_END)
                    .put("transferId", transferId)
                    .put("attachmentId", attachment.id)
                    .put("fileSize", offset));
            handler.getServer().log("FILE", "Đã gửi " + attachment.fileName + " cho "
                    + handler.getUsername());
        } catch (IOException e) {
            handler.getServer().log("ERROR", "Lỗi gửi tệp " + attachment.fileName + ": " + e.getMessage());
        }
    }

    public void cleanup(ClientHandler handler) {
        for (UploadSession session : uploads.values()) {
            if (session.handler == handler) {
                uploads.remove(session.transferId);
                try {
                    session.output.close();
                } catch (IOException ignored) {
                }
                cleanupFile(session.temp);
            }
        }
    }

    private void fail(ClientHandler handler, UploadSession session, String message) {
        uploads.remove(session.transferId);
        try {
            session.output.close();
        } catch (IOException ignored) {
        }
        cleanupFile(session.temp);
        handler.send(Packet.of(PacketType.FILE_PROGRESS)
                .put("transferId", session.transferId)
                .put("failed", true).put("message", message));
        handler.send(Packet.of(PacketType.ERROR).put("message", message));
        handler.getServer().log("ERROR", message);
    }

    private void cleanupFile(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
        }
    }

    private static class UploadSession {
        final String transferId;
        final ClientHandler handler;
        final Path temp;
        final String fileName;
        final long size;
        final String mimeType;
        final String purpose;
        final long conversationId;
        final String msgType;
        final long replyToId;
        final int durationSec;
        final String caption;
        final OutputStream output;
        long received;
        long lastProgress;

        UploadSession(String transferId, ClientHandler handler, Path temp, String fileName, long size,
                      String mimeType, String purpose, long conversationId, String msgType,
                      long replyToId, int durationSec, String caption, OutputStream output) {
            this.transferId = transferId;
            this.handler = handler;
            this.temp = temp;
            this.fileName = fileName;
            this.size = size;
            this.mimeType = mimeType;
            this.purpose = purpose;
            this.conversationId = conversationId;
            this.msgType = msgType;
            this.replyToId = replyToId;
            this.durationSec = durationSec;
            this.caption = caption;
            this.output = output;
        }
    }
}
