package com.chatapp.common.protocol;

import com.chatapp.common.model.Message;
import com.chatapp.common.model.User;
import com.chatapp.common.util.Constants;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FramingUtilsTest {

    @Test
    void jsonFrameRoundTripPreservesVietnameseTextAndNestedObjects() throws Exception {
        Message message = new Message();
        message.id = 42;
        message.conversationId = 7;
        message.senderId = 3;
        message.senderName = "Nguyễn Văn Ánh";
        message.content = "Xin chào 👋, hẹn gặp lại lúc 20:30!";
        message.msgType = "TEXT";

        Packet packet = Packet.of(PacketType.MESSAGE_NEW)
                .put("message", message)
                .put("conversationId", 7L)
                .put("ack", true);

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        FramingUtils.writeJson(new DataOutputStream(bytes), packet);

        Frame frame = FramingUtils.readFrame(
                new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
        assertEquals(FrameType.JSON, frame.type());

        Packet decoded = FramingUtils.readJson(frame);
        assertEquals(PacketType.MESSAGE_NEW, decoded.getType());
        assertEquals(packet.getRequestId(), decoded.getRequestId());
        assertTrue(decoded.getBoolean("ack"));
        assertEquals(7L, decoded.getLong("conversationId"));

        Message restored = decoded.getObject("message", Message.class);
        assertEquals(42, restored.id);
        assertEquals("Nguyễn Văn Ánh", restored.senderName);
        assertEquals("Xin chào 👋, hẹn gặp lại lúc 20:30!", restored.content);
    }

    @Test
    void binaryFrameRoundTripPreservesMetadataAndChunk() throws Exception {
        byte[] chunk = new byte[Constants.CHUNK_SIZE];
        for (int i = 0; i < chunk.length; i++) chunk[i] = (byte) (i % 251);

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        FramingUtils.writeBinary(new DataOutputStream(bytes),
                Map.of("transferId", "transfer-123", "offset", 65_536L, "attachmentId", 9L), chunk);

        Frame frame = FramingUtils.readFrame(
                new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
        assertEquals(FrameType.BINARY, frame.type());

        FramingUtils.BinaryPayload payload = FramingUtils.decodeBinary(frame);
        assertEquals("transfer-123", payload.getString("transferId"));
        assertEquals(65_536L, payload.getLong("offset"));
        assertEquals(9L, payload.getLong("attachmentId"));
        assertArrayEquals(chunk, payload.data());
    }

    @Test
    void frameLayoutStartsWithIntLengthThenUnsignedTypeByte() throws Exception {
        Packet packet = Packet.of(PacketType.PING);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        FramingUtils.writeJson(new DataOutputStream(bytes), packet);
        byte[] encoded = bytes.toByteArray();

        int declaredLength = ((encoded[0] & 0xFF) << 24) | ((encoded[1] & 0xFF) << 16)
                | ((encoded[2] & 0xFF) << 8) | (encoded[3] & 0xFF);
        assertEquals(encoded.length - 4, declaredLength);
        assertEquals(FrameType.JSON.code(), encoded[4]);
    }

    @Test
    void typedPacketAccessorsConvertJsonNumbersAndCollections() {
        Packet packet = Packet.of(PacketType.MESSAGE_HISTORY_RESULT)
                .put("messages", List.of(Map.of("id", 1, "content", "a"), Map.of("id", 2, "content", "b")))
                .put("reactions", Map.of("LIKE", List.of(1, 2, 3)))
                .put("limit", 100);

        List<Message> messages = packet.getList("messages", Message.class);
        assertEquals(2, messages.size());
        assertEquals("b", messages.get(1).content);

        Map<String, List<Long>> reactions = packet.getLongListMap("reactions");
        assertEquals(List.of(1L, 2L, 3L), reactions.get("LIKE"));
        assertEquals(100, packet.getInt("limit"));
        assertEquals(100L, packet.getLong("limit"));
    }

    @Test
    void rejectsInvalidFrameLengthsAndWrongFrameTypes() throws Exception {
        byte[] invalid = new byte[]{0, 0, 0, 0};
        assertThrows(java.io.IOException.class, () -> FramingUtils.readFrame(
                new DataInputStream(new ByteArrayInputStream(invalid))));

        Frame json = new Frame(FrameType.JSON, "{}".getBytes(StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class, () -> FramingUtils.decodeBinary(json));

        Frame binary = new Frame(FrameType.BINARY, new byte[]{0, 0, 0, 4, '{', '}', 1});
        assertThrows(IllegalArgumentException.class, () -> FramingUtils.decodeBinary(binary));
    }

    @Test
    void userModelSupportsAvatarAndOnlineStatus() {
        User user = new User(5, "anhnv", "Nguyễn Văn Ánh");
        user.status = "ONLINE";
        user.avatarData = "iVBORw0KGgo=";
        assertTrue(user.isOnline());
        assertInstanceOf(String.class, user.avatarData);
    }
}
