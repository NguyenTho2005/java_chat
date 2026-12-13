package com.chatapp.server.core;

import com.chatapp.common.model.User;
import com.chatapp.common.protocol.Packet;
import com.chatapp.common.protocol.PacketType;
import com.chatapp.common.util.Constants;
import com.chatapp.common.util.FileUtils;
import com.chatapp.server.dao.ConversationDAO;
import com.chatapp.server.dao.DatabaseManager;
import com.chatapp.server.dao.FriendDAO;
import com.chatapp.server.dao.MessageDAO;
import com.chatapp.server.dao.UserDAO;
import com.chatapp.server.service.AuthService;
import com.chatapp.server.service.ChatService;
import com.chatapp.server.service.FileTransferService;
import com.chatapp.server.service.FriendService;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class TcpServer {
    private final int port;
    private final ConnectionManager connections = new ConnectionManager();
    private final CopyOnWriteArrayList<Consumer<LogEvent>> logListeners = new CopyOnWriteArrayList<>();
    private volatile boolean running;
    private volatile ServerSocket serverSocket;
    private volatile Thread acceptThread;
    private volatile ExecutorService clientPool;
    private volatile HeartbeatMonitor heartbeatMonitor;
    private volatile DatabaseManager database;
    private volatile UserDAO userDAO;
    private volatile FriendDAO friendDAO;
    private volatile ConversationDAO conversationDAO;
    private volatile MessageDAO messageDAO;
    private volatile AuthService authService;
    private volatile FriendService friendService;
    private volatile ChatService chatService;
    private volatile FileTransferService fileTransferService;
    private volatile long startedAt;

    public TcpServer(int port) {
        this.port = port;
    }

    public synchronized void start() throws Exception {
        if (running) return;
        FileUtils.ensureDirectories();
        database = new DatabaseManager(Constants.databasePath());
        database.initialize();
        userDAO = new UserDAO(database);
        friendDAO = new FriendDAO(database);
        conversationDAO = new ConversationDAO(database);
        messageDAO = new MessageDAO(database);
        authService = new AuthService(userDAO, friendDAO, connections);
        friendService = new FriendService(friendDAO, userDAO, connections);
        chatService = new ChatService(conversationDAO, messageDAO, userDAO, friendDAO, connections);
        fileTransferService = new FileTransferService(chatService, authService, userDAO, messageDAO);

        ServerSocket socket = new ServerSocket();
        socket.setReuseAddress(true);
        socket.bind(new InetSocketAddress(port), 100);
        serverSocket = socket;
        clientPool = Executors.newCachedThreadPool(r -> {
            Thread thread = new Thread(r, "client-handler");
            thread.setDaemon(true);
            return thread;
        });
        heartbeatMonitor = new HeartbeatMonitor(connections, this);
        heartbeatMonitor.start();
        running = true;
        startedAt = System.currentTimeMillis();
        acceptThread = new Thread(this::acceptLoop, "tcp-accept");
        acceptThread.setDaemon(true);
        acceptThread.start();
        log("INFO", "Máy chủ khởi động tại " + socket.getInetAddress().getHostAddress() + ":" + socket.getLocalPort());
        log("INFO", "Cơ sở dữ liệu: " + database.getDatabasePath());
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket socket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(this, socket);
                connections.add(handler);
                clientPool.submit(handler);
            } catch (IOException e) {
                if (running) log("ERROR", "Lỗi chấp nhận kết nối: " + e.getMessage());
            }
        }
    }

    public synchronized void stop() {
        if (!running) return;
        running = false;
        log("INFO", "Đang dừng máy chủ...");
        try {
            if (serverSocket != null) serverSocket.close();
        } catch (IOException ignored) {
        }
        connections.closeAll();
        if (heartbeatMonitor != null) heartbeatMonitor.stop();
        if (clientPool != null) {
            clientPool.shutdownNow();
            try {
                if (!clientPool.awaitTermination(3, TimeUnit.SECONDS))
                    log("WARN", "Luồng client chưa dừng sau 3 giây");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        log("INFO", "Máy chủ đã dừng");
    }

    public void connectionClosed(ClientHandler handler) {
        User user = handler.getUser();
        connections.remove(handler);
        if (fileTransferService != null) fileTransferService.cleanup(handler);
        if (user != null && authService != null) {
            authService.goOffline(user);
            log("INFO", "Ngắt kết nối: " + user.username + " (" + handler.getRemoteAddress() + ")");
        } else {
            log("INFO", "Đóng kết nối " + handler.getRemoteAddress());
        }
    }

    public void kick(ClientHandler handler) {
        if (handler == null) return;
        handler.send(Packet.of(PacketType.KICKED).put("message", "Bạn đã bị quản trị viên ngắt kết nối"));
        log("INFO", "Quản trị viên ngắt kết nối " + handler.getRemoteAddress());
        Thread thread = new Thread(() -> {
            try {
                Thread.sleep(300);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            handler.close();
        }, "kick-client");
        thread.setDaemon(true);
        thread.start();
    }

    public void kick(long userId) {
        kick(connections.get(userId));
    }

    public void addLogListener(Consumer<LogEvent> listener) {
        logListeners.add(listener);
    }

    public void removeLogListener(Consumer<LogEvent> listener) {
        logListeners.remove(listener);
    }

    public void log(String level, String message) {
        LogEvent event = new LogEvent(LocalDateTime.now(), level, message);
        for (Consumer<LogEvent> listener : logListeners) {
            try {
                listener.accept(event);
            } catch (Exception ignored) {
            }
        }
    }

    public ServerStats stats() {
        int users = 0;
        int groups = 0;
        int messages = 0;
        try {
            if (userDAO != null) users = userDAO.countAll();
            if (conversationDAO != null) groups = conversationDAO.countGroups();
            if (messageDAO != null) messages = messageDAO.countAll();
        } catch (Exception ignored) {
        }
        return new ServerStats(getPort(), running, users, connections.onlineCount(), groups, messages, startedAt);
    }

    public List<ClientHandler> clients() {
        return connections.snapshot();
    }

    public boolean isRunning() {
        return running;
    }

    public int getPort() {
        ServerSocket socket = serverSocket;
        return socket == null ? port : socket.getLocalPort();
    }

    public ConnectionManager getConnections() {
        return connections;
    }

    public AuthService getAuthService() {
        return authService;
    }

    public FriendService getFriendService() {
        return friendService;
    }

    public ChatService getChatService() {
        return chatService;
    }

    public FileTransferService getFileTransferService() {
        return fileTransferService;
    }

    public record LogEvent(LocalDateTime time, String level, String message) {
        private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

        public String formatted() {
            return "[" + time.format(FORMAT) + "] [" + level + "] " + message;
        }
    }

    public record ServerStats(int port, boolean running, int totalUsers, int onlineClients,
                              int activeGroups, int totalMessages, long startedAt) {
    }
}
