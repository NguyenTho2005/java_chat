package com.chatapp.server.core;

import com.chatapp.common.model.User;
import com.chatapp.common.protocol.Packet;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

public class ConnectionManager {
    private final Map<Long, ClientHandler> byUser = new ConcurrentHashMap<>();
    private final CopyOnWriteArraySet<ClientHandler> handlers = new CopyOnWriteArraySet<>();

    public void add(ClientHandler handler) {
        handlers.add(handler);
    }

    public boolean authenticate(ClientHandler handler, User user) {
        ClientHandler previous = byUser.putIfAbsent(user.id, handler);
        return previous == null;
    }

    public void remove(ClientHandler handler) {
        handlers.remove(handler);
        if (handler.getUser() != null) {
            byUser.remove(handler.getUser().id, handler);
        }
    }

    public ClientHandler get(long userId) {
        return byUser.get(userId);
    }

    public boolean isOnline(long userId) {
        ClientHandler handler = byUser.get(userId);
        return handler != null && handler.isOpen();
    }

    public void sendToUser(long userId, Packet packet) {
        ClientHandler handler = byUser.get(userId);
        if (handler != null) handler.send(packet);
    }

    public void sendToUsers(Collection<Long> userIds, Packet packet) {
        for (Long userId : userIds) sendToUser(userId, packet);
    }

    public void broadcast(Packet packet) {
        for (ClientHandler handler : handlers) {
            if (handler.isAuthenticated()) handler.send(packet);
        }
    }

    public int onlineCount() {
        return (int) handlers.stream().filter(ClientHandler::isAuthenticated).count();
    }

    public List<ClientHandler> snapshot() {
        List<ClientHandler> list = new ArrayList<>(handlers);
        list.sort(Comparator.comparing(ClientHandler::getConnectedAt));
        return list;
    }

    public List<ClientHandler> authenticatedSnapshot() {
        return snapshot().stream().filter(ClientHandler::isAuthenticated).toList();
    }

    public void closeAll() {
        for (ClientHandler handler : new ArrayList<>(handlers)) handler.close();
    }
}
