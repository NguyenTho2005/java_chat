package com.chatapp;

import com.chatapp.common.model.Attachment;
import com.chatapp.common.model.Conversation;
import com.chatapp.common.model.FriendRequest;
import com.chatapp.common.model.Message;
import com.chatapp.common.model.User;
import com.chatapp.common.protocol.Frame;
import com.chatapp.common.protocol.FrameType;
import com.chatapp.common.protocol.FramingUtils;
import com.chatapp.common.protocol.Packet;
import com.chatapp.common.protocol.PacketType;
import com.chatapp.server.core.TcpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end test over real TCP sockets. It covers registration, login, friend
 * requests, private chat, read receipts, typing, reactions, recall, profile
 * updates, groups, chunked file upload and download.
 */
@Timeout(90)
class ChatServerIntegrationTest {

    @TempDir
    Path tempDir;

    private TcpServer server;
    private final List<TestClient> clients = new java.util.ArrayList<>();
    private String oldDataDir;
    private String oldStorageDir;

    @BeforeEach
    void startServer() throws Exception {
        oldDataDir = System.getProperty("chatapp.data.dir");
        oldStorageDir = System.getProperty("chatapp.storage.dir");
        System.setProperty("chatapp.data.dir", tempDir.resolve("data").toString());
        System.setProperty("chatapp.storage.dir", tempDir.resolve("storage").toString());

        server = new TcpServer(0);
        server.start();
        assertTrue(server.getPort() > 0);
    }

    @AfterEach
    void stopServer() {
        for (TestClient client : clients) client.close();
        if (server != null) server.stop();
        restoreProperty("chatapp.data.dir", oldDataDir);
        restoreProperty("chatapp.storage.dir", oldStorageDir);
    }

    private static void restoreProperty(String key, String value) {
        if (value == null) System.clearProperty(key);
        else System.setProperty(key, value);
    }

    @Test
    void fullMessagingAndGroupWorkflow() throws Exception {
        TestClient a = connect();
        TestClient b = connect();
        TestClient c = connect();

        User userA = registerAndLogin(a, "anhnv", "Nguyễn Văn Ánh");
        User userB = registerAndLogin(b, "binhtr", "Trần Thị Bình");
        User userC = registerAndLogin(c, "cuongle", "Lê Quốc Cường");

        assertTrue(userA.id > 0);
        assertEquals("Nguyễn Văn Ánh", userA.displayName);

        Packet search = a.sendAwait(Packet.of(PacketType.USER_SEARCH).put("query", "binh"),
                PacketType.USER_SEARCH_RESULT);
        assertTrue(search.getList("users", User.class).stream().anyMatch(u -> u.id == userB.id));

        Packet online = a.sendAwait(Packet.of(PacketType.USER_ONLINE), PacketType.USER_ONLINE_RESULT);
        List<User> onlineUsers = online.getList("users", User.class);
        assertTrue(onlineUsers.stream().anyMatch(u -> u.id == userB.id));
        assertTrue(onlineUsers.stream().anyMatch(u -> u.id == userC.id));
        assertFalse(onlineUsers.stream().anyMatch(u -> u.id == userA.id));
        assertEquals("NONE", onlineUsers.stream().filter(u -> u.id == userB.id).findFirst()
                .orElseThrow().relationStatus);

        becomeFriends(a, userA, b, userB);
        becomeFriends(a, userA, c, userC);

        Packet onlineAfter = a.sendAwait(Packet.of(PacketType.USER_ONLINE), PacketType.USER_ONLINE_RESULT);
        assertEquals("FRIENDS", onlineAfter.getList("users", User.class).stream()
                .filter(u -> u.id == userB.id).findFirst().orElseThrow().relationStatus);

        Conversation privateChat = a.sendAwait(
                Packet.of(PacketType.CONVERSATION_CREATE).put("otherUserId", userB.id),
                PacketType.CONVERSATION_CREATED).getObject("conversation", Conversation.class);
        assertNotNull(privateChat);
        assertFalse(privateChat.isGroup());

        Message first = sendText(a, privateChat.id, "Xin chào Bình, đây là tin nhắn đầu tiên!");
        Message received = b.await(PacketType.MESSAGE_NEW,
                packet -> {
                    Message message = packet.getObject("message", Message.class);
                    return message != null && message.id == first.id;
                }, 5000).getObject("message", Message.class);
        assertEquals("Xin chào Bình, đây là tin nhắn đầu tiên!", received.content);

        b.send(Packet.of(PacketType.READ_RECEIPT)
                .put("conversationId", privateChat.id).put("messageId", first.id));
        Packet read = a.await(PacketType.READ_RECEIPT,
                packet -> packet.getLong("messageId") == first.id
                        && packet.getLong("userId") == userB.id, 5000);
        assertEquals(userB.id, read.getLong("userId"));

        b.send(Packet.of(PacketType.TYPING)
                .put("conversationId", privateChat.id).put("typing", true));
        Packet typing = a.await(PacketType.TYPING,
                packet -> packet.getLong("conversationId") == privateChat.id
                        && packet.getBoolean("typing"), 5000);
        assertEquals(userB.id, typing.getLong("userId"));

        b.send(Packet.of(PacketType.REACTION_SET)
                .put("messageId", first.id).put("reactionType", "LOVE"));
        Packet reaction = a.await(PacketType.REACTION_UPDATED,
                packet -> packet.getLong("messageId") == first.id, 5000);
        assertEquals(List.of(userB.id), reaction.getLongListMap("reactions").get("LOVE"));

        a.send(Packet.of(PacketType.MESSAGE_RECALL).put("messageId", first.id));
        Packet recalled = b.await(PacketType.MESSAGE_UPDATED,
                packet -> packet.getLong("messageId") == first.id
                        && packet.getBoolean("recalled"), 5000);
        assertTrue(recalled.getBoolean("recalled"));

        Message second = sendText(a, privateChat.id, "Tin nhắn thứ hai để chuyển tiếp");
        a.send(Packet.of(PacketType.MESSAGE_FORWARD)
                .put("messageId", second.id).put("conversationId", privateChat.id));
        b.await(PacketType.MESSAGE_NEW,
                packet -> {
                    Message message = packet.getObject("message", Message.class);
                    return message != null && message.id != second.id
                            && "Tin nhắn thứ hai để chuyển tiếp".equals(message.content);
                }, 5000);

        a.send(Packet.of(PacketType.PROFILE_UPDATE)
                .put("displayName", "Ánh Nguyễn").put("bio", "Sinh viên LTM")
                .put("status", "BUSY"));
        Packet profile = a.await(PacketType.PROFILE_UPDATED,
                packet -> {
                    User user = packet.getObject("user", User.class);
                    return user != null && "Ánh Nguyễn".equals(user.displayName);
                }, 5000);
        assertEquals("BUSY", profile.getObject("user", User.class).status);

        testFileTransfer(a, b, privateChat.id, userB.id);
        String rejectedTransferId = UUID.randomUUID().toString();
        a.send(Packet.of(PacketType.FILE_START)
                .put("transferId", rejectedTransferId)
                .put("fileName", "invalid.txt")
                .put("fileSize", 3L)
                .put("purpose", "INVALID"));
        Packet rejectedUpload = a.await(PacketType.FILE_PROGRESS,
                packet -> rejectedTransferId.equals(packet.getString("transferId"))
                        && packet.getBoolean("failed"), 5000);
        assertTrue(rejectedUpload.getString("message").contains("không hợp lệ"));

        Conversation group = a.sendAwait(Packet.of(PacketType.GROUP_CREATE)
                        .put("name", "Nhóm đồ án LTM")
                        .put("memberIds", List.of(userB.id, userC.id)),
                PacketType.CONVERSATION_CREATED).getObject("conversation", Conversation.class);
        assertNotNull(group);
        assertTrue(group.isGroup());
        assertEquals(3, group.members.size());

        Message groupMessage = sendText(a, group.id, "Chào cả nhóm!");
        b.await(PacketType.MESSAGE_NEW,
                packet -> {
                    Message message = packet.getObject("message", Message.class);
                    return message != null && message.id == groupMessage.id;
                }, 5000);
        c.await(PacketType.MESSAGE_NEW,
                packet -> {
                    Message message = packet.getObject("message", Message.class);
                    return message != null && message.id == groupMessage.id;
                }, 5000);

        a.send(Packet.of(PacketType.GROUP_UPDATE)
                .put("conversationId", group.id)
                .put("action", "RENAME")
                .put("value", "Nhóm LTM đổi tên"));
        b.await(PacketType.CONVERSATION_NEW,
                packet -> {
                    Conversation conversation = packet.getObject("conversation", Conversation.class);
                    return conversation != null && conversation.id == group.id
                            && "Nhóm LTM đổi tên".equals(conversation.name);
                }, 5000);

        a.send(Packet.of(PacketType.GROUP_UPDATE)
                .put("conversationId", group.id)
                .put("action", "KICK")
                .put("targetUserId", userC.id));
        Packet kicked = c.await(PacketType.GROUP_UPDATED,
                packet -> packet.getBoolean("removed")
                        && packet.getLong("conversationId") == group.id, 5000);
        assertTrue(kicked.getBoolean("removed"));

        b.send(Packet.of(PacketType.GROUP_LEAVE).put("conversationId", group.id));
        b.await(PacketType.GROUP_UPDATED,
                packet -> packet.getBoolean("removed")
                        && packet.getLong("conversationId") == group.id, 5000);
        a.await(PacketType.CONVERSATION_NEW,
                packet -> {
                    Conversation conversation = packet.getObject("conversation", Conversation.class);
                    return conversation != null && conversation.id == group.id
                            && conversation.members.size() == 1;
                }, 5000);
    }

    private void testFileTransfer(TestClient a, TestClient b, long conversationId, long receiverId)
            throws Exception {
        byte[] content = "Nội dung tệp thử nghiệm - ZaloChat TCP 2026".getBytes(StandardCharsets.UTF_8);
        String transferId = UUID.randomUUID().toString();
        a.send(Packet.of(PacketType.FILE_START)
                .put("transferId", transferId)
                .put("fileName", "tai-lieu.txt")
                .put("fileSize", (long) content.length)
                .put("mimeType", "text/plain")
                .put("purpose", "CHAT")
                .put("conversationId", conversationId)
                .put("msgType", "FILE")
                .put("replyToId", 0L)
                .put("durationSec", 0)
                .put("caption", "Tài liệu đính kèm"));
        a.sendBinary(java.util.Map.of("transferId", transferId, "offset", 0L), content);
        a.send(Packet.of(PacketType.FILE_END).put("transferId", transferId));

        Packet committed = a.await(PacketType.FILE_PROGRESS,
                packet -> transferId.equals(packet.getString("transferId"))
                        && packet.getBoolean("complete"), 8000);
        assertEquals(content.length, committed.getLong("received"));

        Packet messagePacket = b.await(PacketType.MESSAGE_NEW,
                packet -> {
                    Message message = packet.getObject("message", Message.class);
                    return message != null && message.firstAttachment() != null
                            && message.conversationId == conversationId;
                }, 8000);
        Message message = messagePacket.getObject("message", Message.class);
        Attachment attachment = message.firstAttachment();
        assertNotNull(attachment);
        assertEquals("tai-lieu.txt", attachment.fileName);
        assertEquals(content.length, attachment.fileSize);

        String downloadId = UUID.randomUUID().toString();
        b.send(Packet.of(PacketType.FILE_DOWNLOAD)
                .put("attachmentId", attachment.id)
                .put("transferId", downloadId));
        Packet start = b.await(PacketType.FILE_DOWNLOAD_START,
                packet -> downloadId.equals(packet.getString("transferId")), 5000);
        long total = start.getLong("fileSize");
        assertEquals(content.length, total);

        ByteArrayOutputStream downloaded = new ByteArrayOutputStream();
        while (downloaded.size() < total) {
            FramingUtils.BinaryPayload payload = b.awaitBinary(5000);
            assertNotNull(payload);
            downloaded.write(payload.data());
        }
        b.await(PacketType.FILE_DOWNLOAD_END,
                packet -> downloadId.equals(packet.getString("transferId")), 5000);
        assertArrayEquals(content, downloaded.toByteArray());

        Message historyMessage = b.sendAwait(Packet.of(PacketType.MESSAGE_HISTORY)
                        .put("conversationId", conversationId)
                        .put("beforeId", 0L)
                        .put("limit", 100),
                PacketType.MESSAGE_HISTORY_RESULT)
                .getList("messages", Message.class).stream()
                .filter(item -> item.id == message.id).findFirst().orElse(null);
        assertNotNull(historyMessage);
        assertNotNull(historyMessage.firstAttachment());
    }

    private Message sendText(TestClient client, long conversationId, String text) throws Exception {
        Packet response = client.sendAwait(Packet.of(PacketType.MESSAGE_SEND)
                        .put("conversationId", conversationId)
                        .put("msgType", "TEXT")
                        .put("content", text),
                PacketType.MESSAGE_NEW);
        Message message = response.getObject("message", Message.class);
        assertNotNull(message);
        assertEquals(text, message.content);
        return message;
    }

    private void becomeFriends(TestClient requester, User requesterUser, TestClient target, User targetUser)
            throws Exception {
        requester.send(Packet.of(PacketType.FRIEND_REQUEST).put("targetUserId", targetUser.id));
        Packet targetData = target.await(PacketType.FRIEND_DATA,
                packet -> packet.getList("incoming", FriendRequest.class).stream()
                        .anyMatch(request -> request.requesterId == requesterUser.id), 5000);
        FriendRequest request = targetData.getList("incoming", FriendRequest.class).stream()
                .filter(item -> item.requesterId == requesterUser.id).findFirst().orElseThrow();

        target.send(Packet.of(PacketType.FRIEND_RESPOND)
                .put("requestId", request.id).put("accept", true));
        target.await(PacketType.FRIEND_DATA,
                packet -> packet.getList("friends", User.class).stream()
                        .anyMatch(user -> user.id == requesterUser.id), 5000);
        requester.await(PacketType.FRIEND_DATA,
                packet -> packet.getList("friends", User.class).stream()
                        .anyMatch(user -> user.id == targetUser.id), 5000);
    }

    private User registerAndLogin(TestClient client, String username, String displayName) throws Exception {
        Packet registered = client.sendAwait(Packet.of(PacketType.REGISTER)
                .put("username", username)
                .put("password", "matkhau123")
                .put("displayName", displayName), PacketType.REGISTER_RESULT);
        assertTrue(registered.getBoolean("success"));

        Packet loggedIn = client.sendAwait(Packet.of(PacketType.LOGIN)
                .put("username", username)
                .put("password", "matkhau123"), PacketType.LOGIN_RESULT);
        assertTrue(loggedIn.getBoolean("success"));
        User user = loggedIn.getObject("user", User.class);
        assertNotNull(user);
        return user;
    }

    private TestClient connect() throws IOException {
        TestClient client = new TestClient(server.getPort());
        clients.add(client);
        return client;
    }

    private static class TestClient implements AutoCloseable {
        private final Socket socket;
        private final DataInputStream input;
        private final DataOutputStream output;
        private final BlockingQueue<Packet> packets = new LinkedBlockingQueue<>();
        private final BlockingQueue<FramingUtils.BinaryPayload> binaries = new LinkedBlockingQueue<>();
        private final Thread reader;
        private volatile boolean closed;

        TestClient(int port) throws IOException {
            socket = new Socket("127.0.0.1", port);
            socket.setTcpNoDelay(true);
            input = new DataInputStream(new java.io.BufferedInputStream(socket.getInputStream()));
            output = new DataOutputStream(new java.io.BufferedOutputStream(socket.getOutputStream()));
            reader = new Thread(this::readLoop, "test-client-reader");
            reader.setDaemon(true);
            reader.start();
        }

        private void readLoop() {
            try {
                while (!closed) {
                    Frame frame = FramingUtils.readFrame(input);
                    if (frame.type() == FrameType.JSON) packets.offer(FramingUtils.readJson(frame));
                    else if (frame.type() == FrameType.BINARY) {
                        binaries.offer(FramingUtils.decodeBinary(frame));
                    }
                }
            } catch (Exception ignored) {
            }
        }

        void send(Packet packet) throws IOException {
            synchronized (output) {
                FramingUtils.writeJson(output, packet);
            }
        }

        void sendBinary(java.util.Map<String, Object> metadata, byte[] data) throws IOException {
            synchronized (output) {
                FramingUtils.writeBinary(output, metadata, data);
            }
        }

        Packet sendAwait(Packet packet, PacketType expected) throws Exception {
            send(packet);
            return await(expected, item -> true, 5000);
        }

        Packet await(PacketType type, Predicate<Packet> predicate, long timeoutMs) throws Exception {
            long deadline = System.currentTimeMillis() + timeoutMs;
            while (System.currentTimeMillis() < deadline) {
                Packet packet = packets.poll(50, TimeUnit.MILLISECONDS);
                if (packet == null) continue;
                if (packet.getType() == type && predicate.test(packet)) return packet;
            }
            throw new AssertionError("Không nhận được gói " + type + " trong " + timeoutMs + "ms");
        }

        FramingUtils.BinaryPayload awaitBinary(long timeoutMs) throws InterruptedException {
            return binaries.poll(timeoutMs, TimeUnit.MILLISECONDS);
        }

        @Override
        public void close() {
            closed = true;
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }
}
