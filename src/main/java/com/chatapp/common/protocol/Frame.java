package com.chatapp.common.protocol;

public record Frame(FrameType type, byte[] payload) {
}
