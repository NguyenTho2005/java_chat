package com.chatapp.common.protocol;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Length-prefixed framing:
 *   int32 frameLength | uint8 frameType | payload[frameLength - 1]
 *
 * JSON frames contain the UTF-8 JSON of a Packet. Binary frames contain:
 *   int32 metadataLength | metadata JSON | raw chunk.
 */
public final class FramingUtils {
    public static final int MAX_FRAME_SIZE = 8 * 1024 * 1024;
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private FramingUtils() {
    }

    public static void writeJson(DataOutputStream out, Packet packet) throws IOException {
        byte[] payload = packet.toJson().getBytes(StandardCharsets.UTF_8);
        writeFrame(out, FrameType.JSON, payload);
    }

    public static void writeBinary(DataOutputStream out, Map<String, Object> metadata, byte[] chunk) throws IOException {
        writeFrame(out, FrameType.BINARY, encodeBinaryPayload(metadata, chunk));
    }

    public static byte[] encodeBinaryPayload(Map<String, Object> metadata, byte[] chunk) throws IOException {
        byte[] meta = GSON.toJson(metadata).getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream buffer = new ByteArrayOutputStream(4 + meta.length + chunk.length);
        try (DataOutputStream header = new DataOutputStream(buffer)) {
            header.writeInt(meta.length);
            header.write(meta);
            header.write(chunk);
        }
        return buffer.toByteArray();
    }

    public static void writeFrame(DataOutputStream out, FrameType type, byte[] payload) throws IOException {
        int frameLength = 1 + payload.length;
        if (frameLength > MAX_FRAME_SIZE) {
            throw new IOException("Frame too large: " + frameLength);
        }
        out.writeInt(frameLength);
        out.writeByte(type.code());
        out.write(payload);
        out.flush();
    }

    public static Frame readFrame(DataInputStream in) throws IOException {
        int frameLength;
        try {
            frameLength = in.readInt();
        } catch (EOFException e) {
            throw e;
        }
        if (frameLength <= 0 || frameLength > MAX_FRAME_SIZE) {
            throw new IOException("Invalid frame length: " + frameLength);
        }
        int typeCode = in.readUnsignedByte();
        FrameType type = FrameType.fromCode(typeCode);
        byte[] payload = new byte[frameLength - 1];
        in.readFully(payload);
        return new Frame(type, payload);
    }

    public static Packet readJson(Frame frame) {
        if (frame.type() != FrameType.JSON) {
            throw new IllegalArgumentException("Not a JSON frame");
        }
        return Packet.fromJson(new String(frame.payload(), StandardCharsets.UTF_8));
    }

    public static BinaryPayload decodeBinary(Frame frame) {
        if (frame.type() != FrameType.BINARY) {
            throw new IllegalArgumentException("Not a binary frame");
        }
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(frame.payload()))) {
            int metaLength = in.readInt();
            if (metaLength < 0 || metaLength > frame.payload().length - 4) {
                throw new IllegalArgumentException("Invalid binary metadata length");
            }
            byte[] meta = new byte[metaLength];
            in.readFully(meta);
            byte[] chunk = new byte[frame.payload().length - 4 - metaLength];
            in.readFully(chunk);
            Map<String, Object> metadata = GSON.fromJson(new String(meta, StandardCharsets.UTF_8),
                    new com.google.gson.reflect.TypeToken<LinkedHashMap<String, Object>>() { }.getType());
            return new BinaryPayload(metadata == null ? Map.of() : metadata, chunk);
        } catch (IOException e) {
            throw new IllegalArgumentException("Cannot decode binary frame", e);
        }
    }

    public record BinaryPayload(Map<String, Object> metadata, byte[] data) {
        public String getString(String key) {
            Object value = metadata.get(key);
            return value == null ? null : String.valueOf(value);
        }

        public long getLong(String key) {
            Object value = metadata.get(key);
            if (value instanceof Number number) return number.longValue();
            return value == null ? 0L : Long.parseLong(String.valueOf(value));
        }
    }
}
