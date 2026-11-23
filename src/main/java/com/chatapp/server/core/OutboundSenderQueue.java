package com.chatapp.server.core;

import com.chatapp.common.protocol.FrameType;
import com.chatapp.common.protocol.FramingUtils;
import com.chatapp.common.protocol.Packet;

import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Single writer thread per connection. Every frame is written by this thread,
 * preventing concurrent DataOutputStream access from corrupting TCP frames.
 */
public class OutboundSenderQueue {
    private final DataOutputStream output;
    private final BlockingQueue<OutboundFrame> queue = new LinkedBlockingQueue<>();
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final Thread writer;
    private volatile Consumer<Throwable> errorHandler = error -> { };
    private static final OutboundFrame POISON = new OutboundFrame(null, null);

    public OutboundSenderQueue(DataOutputStream output) {
        this.output = output;
        this.writer = new Thread(this::writeLoop, "server-writer");
        this.writer.setDaemon(true);
    }

    public void start() {
        writer.start();
    }

    public void setErrorHandler(Consumer<Throwable> handler) {
        this.errorHandler = handler == null ? error -> { } : handler;
    }

    public void sendJson(Packet packet) {
        if (!running.get()) return;
        queue.offer(new OutboundFrame(FrameType.JSON, packet.toJson().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    public void sendBinary(Map<String, Object> metadata, byte[] chunk) {
        if (!running.get()) return;
        try {
            queue.offer(new OutboundFrame(FrameType.BINARY, FramingUtils.encodeBinaryPayload(metadata, chunk)));
        } catch (IOException e) {
            errorHandler.accept(e);
        }
    }

    private void writeLoop() {
        try {
            while (running.get()) {
                OutboundFrame frame = queue.take();
                if (frame == POISON) break;
                FramingUtils.writeFrame(output, frame.type(), frame.payload());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            if (running.get()) errorHandler.accept(e);
        } finally {
            running.set(false);
        }
    }

    public void close() {
        if (running.compareAndSet(true, false)) {
            queue.offer(POISON);
            writer.interrupt();
        }
    }

    public int pendingFrames() {
        return queue.size();
    }

    private record OutboundFrame(FrameType type, byte[] payload) {
    }
}
