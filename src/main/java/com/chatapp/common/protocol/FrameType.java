package com.chatapp.common.protocol;

public enum FrameType {
    JSON(0x01),
    BINARY(0x02);

    private final int code;

    FrameType(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    public static FrameType fromCode(int code) {
        return switch (code) {
            case 0x01 -> JSON;
            case 0x02 -> BINARY;
            default -> throw new IllegalArgumentException("Unknown frame type: " + code);
        };
    }
}
