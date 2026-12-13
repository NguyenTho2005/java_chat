package com.chatapp.server.core;

import com.chatapp.common.model.User;
import com.chatapp.common.protocol.Frame;
import com.chatapp.common.protocol.FrameType;
import com.chatapp.common.protocol.FramingUtils;
import com.chatapp.common.protocol.Packet;
import com.chatapp.common.protocol.PacketType;
import com.chatapp.common.util.AvatarDataUtil;
import com.chatapp.server.service.ServiceException;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.Socket;
import java.net.SocketException;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

public class ClientHandler implements Runnable {
    private final TcpServer server;
    private final Socket socket;
    private final ConnectionManager connections;
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private final long connectedAt = System.currentTimeMillis();
    private volatile long lastActivity = System.currentTimeMillis();
    private volatile User user;
    private volatile OutboundSenderQueue sender;
    private volatile boolean open = true;

    public ClientHandler(TcpServer server, Socket socket) {
        this.server = server;
        this.socket = socket;
        this.connections = server.getConnections();
    }

    @Override
    public void run() {
        try {
            socket.setTcpNoDelay(true);
            socket.setKeepAlive(true);
            DataInputStream input = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
            DataOutputStream output = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
            sender = new OutboundSenderQueue(output);
            sender.setErrorHandler(error -> close());
            sender.start();
            server.log("INFO", "Kết nối mới từ " + getRemoteAddress());
            while (open) {
                Frame frame = FramingUtils.readFrame(input);
                lastActivity = System.currentTimeMillis();
                if (frame.type() == FrameType.JSON) {
                    Packet packet = FramingUtils.readJson(frame);
                    handlePacket(packet);
                } else if (frame.type() == FrameType.BINARY) {
                    if (!isAuthenticated()) {
                        sendError(null, "Bạn chưa đăng nhập");
                        continue;
                    }
                    server.getFileTransferService().handleChunk(this, FramingUtils.decodeBinary(frame));
                }
            }
        } catch (EOFException | SocketException ignored) {
        } catch (Exception e) {
            if (open) server.log("ERROR", "Lỗi kết nối " + getRemoteAddress() + ": " + e.getMessage());
        } finally {
            close();
        }
    }

    private void handlePacket(Packet packet) {
        if (packet.getType() == null) return;
        if (packet.getType() != PacketType.PING && packet.getType() != PacketType.PONG) {
            server.log("PACKET", "← " + packet.getType() + " từ " + (user == null ? getRemoteAddress() : user.username));
        }
        try {
            switch (packet.getType()) {
                case PING -> send(Packet.of(PacketType.PONG));
                case PONG -> { }
                case REGISTER -> handleRegister(packet);
                case LOGIN -> handleLogin(packet);
                case LOGOUT -> close();
                case PROFILE_UPDATE -> handleProfileUpdate(packet);
                case USER_SEARCH -> handleSearch(packet);
                case USER_ONLINE -> handleOnlineUsers(packet);
                case FRIEND_REQUEST -> handleFriendRequest(packet);
                case FRIEND_RESPOND -> handleFriendRespond(packet);
                case CONVERSATION_CREATE -> handleCreateConversation(packet);
                case GROUP_CREATE -> handleCreateGroup(packet);
                case GROUP_UPDATE -> handleGroupUpdate(packet);
                case GROUP_LEAVE -> handleGroupLeave(packet);
                case MESSAGE_SEND -> handleSendMessage(packet);
                case MESSAGE_HISTORY -> handleHistory(packet);
                case MESSAGE_RECALL -> handleRecall(packet);
                case MESSAGE_DELETE -> handleDelete(packet);
                case MESSAGE_FORWARD -> handleForward(packet);
                case REACTION_SET -> handleReaction(packet);
                case TYPING -> handleTyping(packet);
                case READ_RECEIPT -> handleRead(packet);
                case FILE_START -> server.getFileTransferService().handleStart(this, packet);
                case FILE_END -> server.getFileTransferService().handleEnd(this, packet);
                case FILE_DOWNLOAD -> server.getFileTransferService().handleDownload(this, packet);
                default -> sendError(packet.getRequestId(), "Loại yêu cầu không được hỗ trợ");
            }
        } catch (ServiceException e) {
            if (packet.getType() == PacketType.FILE_START || packet.getType() == PacketType.FILE_END) {
                send(Packet.of(PacketType.FILE_PROGRESS)
                        .put("transferId", packet.getString("transferId"))
                        .put("failed", true).put("message", e.getMessage()));
            }
            sendError(packet.getRequestId(), e.getMessage());
        } catch (Exception e) {
            server.log("ERROR", "Xử lý " + packet.getType() + " thất bại: " + e.getMessage());
            sendError(packet.getRequestId(), "Máy chủ gặp lỗi khi xử lý yêu cầu");
        }
    }

    private void handleRegister(Packet packet) throws Exception {
        if (isAuthenticated()) throw new ServiceException("Bạn đã đăng nhập");
        User created = server.getAuthService().register(packet.getString("username"),
                packet.getString("password"), packet.getString("displayName"));
        send(Packet.of(PacketType.REGISTER_RESULT, packet.getRequestId())
                .put("success", true)
                .put("message", "Đăng ký thành công! Hãy đăng nhập để tiếp tục.")
                .put("user", created));
        server.log("INFO", "Tài khoản mới: " + created.username);
    }

    private void handleLogin(Packet packet) throws Exception {
        if (isAuthenticated()) throw new ServiceException("Bạn đã đăng nhập");
        User authenticated = server.getAuthService().login(packet.getString("username"),
                packet.getString("password"));
        if (!connections.authenticate(this, authenticated)) {
            sendError(packet.getRequestId(), "Tài khoản đang được đăng nhập ở nơi khác");
            return;
        }
        setUser(authenticated);
        server.getAuthService().markOnline(authenticated);
        AvatarDataUtil.attach(authenticated);
        Packet result = Packet.of(PacketType.LOGIN_RESULT, packet.getRequestId())
                .put("success", true)
                .put("user", authenticated)
                .put("friends", server.getFriendService().friends(authenticated.id))
                .put("incoming", server.getFriendService().incoming(authenticated.id))
                .put("outgoing", server.getFriendService().outgoing(authenticated.id))
                .put("conversations", server.getChatService().listConversations(authenticated.id));
        send(result);
        server.log("INFO", "Đăng nhập: " + authenticated.username + " @ " + getRemoteAddress());
    }

    private void handleProfileUpdate(Packet packet) throws Exception {
        requireAuth();
        User updated = server.getAuthService().updateProfile(user, packet.getString("displayName"),
                packet.getString("bio"), packet.getString("status"));
        AvatarDataUtil.attach(updated);
        setUser(updated);
        send(Packet.of(PacketType.PROFILE_UPDATED, packet.getRequestId()).put("user", updated));
        server.log("INFO", "Cập nhật hồ sơ: " + updated.username);
    }

    private void handleSearch(Packet packet) throws Exception {
        requireAuth();
        send(Packet.of(PacketType.USER_SEARCH_RESULT, packet.getRequestId())
                .put("users", server.getFriendService().search(user, packet.getString("query"))));
    }

    private void handleOnlineUsers(Packet packet) throws Exception {
        requireAuth();
        send(Packet.of(PacketType.USER_ONLINE_RESULT, packet.getRequestId())
                .put("users", server.getFriendService().onlineUsers(user)));
    }

    private void handleFriendRequest(Packet packet) throws Exception {
        requireAuth();
        server.getFriendService().sendRequest(user, packet.getLong("targetUserId"));
        send(server.getFriendService().dataPacket(user.id)
                .put("success", true)
                .put("message", "Đã gửi lời mời kết bạn"));
    }

    private void handleFriendRespond(Packet packet) throws Exception {
        requireAuth();
        server.getFriendService().respond(user, packet.getLong("requestId"), packet.getBoolean("accept"));
        send(server.getFriendService().dataPacket(user.id).put("success", true));
    }

    private void handleCreateConversation(Packet packet) throws Exception {
        requireAuth();
        var conversation = server.getChatService().createPrivate(user, packet.getLong("otherUserId"));
        send(Packet.of(PacketType.CONVERSATION_CREATED, packet.getRequestId()).put("conversation", conversation));
    }

    private void handleCreateGroup(Packet packet) throws Exception {
        requireAuth();
        var conversation = server.getChatService().createGroup(user, packet.getString("name"),
                packet.getLongList("memberIds"));
        send(Packet.of(PacketType.CONVERSATION_CREATED, packet.getRequestId()).put("conversation", conversation));
    }

    private void handleGroupUpdate(Packet packet) throws Exception {
        requireAuth();
        server.getChatService().updateGroup(user, packet.getLong("conversationId"),
                packet.getString("action", ""), packet.getString("value"),
                packet.getLongList("memberIds"), packet.getLong("targetUserId"));
        send(Packet.of(PacketType.GROUP_UPDATED, packet.getRequestId()).put("success", true));
    }

    private void handleGroupLeave(Packet packet) throws Exception {
        requireAuth();
        server.getChatService().updateGroup(user, packet.getLong("conversationId"), "LEAVE",
                null, null, 0);
        send(Packet.of(PacketType.GROUP_UPDATED, packet.getRequestId()).put("success", true));
    }

    private void handleSendMessage(Packet packet) throws Exception {
        requireAuth();
        Long reply = packet.has("replyToId") ? packet.getLong("replyToId") : null;
        var message = server.getChatService().sendMessage(user, packet.getLong("conversationId"),
                packet.getString("msgType", "TEXT"), packet.getString("content"),
                reply, null);
        send(Packet.of(PacketType.MESSAGE_NEW, packet.getRequestId()).put("message", message)
                .put("conversationId", message.conversationId).put("ack", true));
    }

    private void handleHistory(Packet packet) throws Exception {
        requireAuth();
        send(Packet.of(PacketType.MESSAGE_HISTORY_RESULT, packet.getRequestId())
                .put("conversationId", packet.getLong("conversationId"))
                .put("messages", server.getChatService().history(user, packet.getLong("conversationId"),
                        packet.getLong("beforeId"), packet.getInt("limit", 100)))
                .put("beforeId", packet.getLong("beforeId")));
    }

    private void handleRecall(Packet packet) throws Exception {
        requireAuth();
        server.getChatService().recall(user, packet.getLong("messageId"));
    }

    private void handleDelete(Packet packet) throws Exception {
        requireAuth();
        server.getChatService().deleteForMe(user, packet.getLong("messageId"));
    }

    private void handleForward(Packet packet) throws Exception {
        requireAuth();
        var message = server.getChatService().forward(user, packet.getLong("messageId"),
                packet.getLong("conversationId"));
        send(Packet.of(PacketType.MESSAGE_NEW, packet.getRequestId()).put("message", message)
                .put("conversationId", message.conversationId).put("ack", true));
    }

    private void handleReaction(Packet packet) throws Exception {
        requireAuth();
        server.getChatService().react(user, packet.getLong("messageId"), packet.getString("reactionType"));
    }

    private void handleTyping(Packet packet) throws Exception {
        requireAuth();
        server.getChatService().typing(user, packet.getLong("conversationId"), packet.getBoolean("typing"));
    }

    private void handleRead(Packet packet) throws Exception {
        requireAuth();
        server.getChatService().readReceipt(user, packet.getLong("conversationId"), packet.getLong("messageId"));
    }

    private void requireAuth() throws ServiceException {
        if (!isAuthenticated()) throw new ServiceException("Vui lòng đăng nhập");
    }

    public void send(Packet packet) {
        OutboundSenderQueue queue = sender;
        if (queue != null) queue.sendJson(packet);
    }

    public void sendBinary(Map<String, Object> metadata, byte[] chunk) {
        OutboundSenderQueue queue = sender;
        if (queue != null) queue.sendBinary(metadata, chunk);
    }

    private void sendError(String requestId, String message) {
        send(Packet.of(PacketType.ERROR, requestId).put("message", message));
    }

    public void close() {
        if (!closed.compareAndSet(false, true)) return;
        open = false;
        OutboundSenderQueue queue = sender;
        if (queue != null) queue.close();
        try {
            socket.close();
        } catch (IOException ignored) {
        }
        server.connectionClosed(this);
    }

    public boolean isOpen() {
        return open && !socket.isClosed();
    }

    public boolean isAuthenticated() {
        return user != null;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getUsername() {
        return user == null ? "-" : user.username;
    }

    public String getDisplayName() {
        return user == null ? "-" : user.displayName;
    }

    public String getStatus() {
        return user == null ? "Chưa đăng nhập" : user.status;
    }

    public String getIp() {
        return socket.getInetAddress().getHostAddress();
    }

    public int getPort() {
        return socket.getPort();
    }

    public String getRemoteAddress() {
        return getIp() + ":" + getPort();
    }

    public long getConnectedAt() {
        return connectedAt;
    }

    public long getLastActivity() {
        return lastActivity;
    }

    public TcpServer getServer() {
        return server;
    }
}
