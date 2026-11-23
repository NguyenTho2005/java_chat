package com.chatapp.server.core;

import com.chatapp.common.util.Constants;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class HeartbeatMonitor {
    private final ConnectionManager connections;
    private final TcpServer server;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "heartbeat-monitor");
        thread.setDaemon(true);
        return thread;
    });

    public HeartbeatMonitor(ConnectionManager connections, TcpServer server) {
        this.connections = connections;
        this.server = server;
    }

    public void start() {
        scheduler.scheduleAtFixedRate(this::check, 5, 5, TimeUnit.SECONDS);
    }

    private void check() {
        long now = System.currentTimeMillis();
        for (ClientHandler handler : connections.snapshot()) {
            long idle = now - handler.getLastActivity();
            if (idle > Constants.HEARTBEAT_TIMEOUT_SECONDS * 1000L) {
                server.log("ERROR", "Heartbeat timeout: " + handler.getRemoteAddress()
                        + (handler.getUsername() == null ? "" : " (" + handler.getUsername() + ")"));
                handler.close();
            }
        }
    }

    public void stop() {
        scheduler.shutdownNow();
    }
}
