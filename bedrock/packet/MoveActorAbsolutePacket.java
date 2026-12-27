package com.jaiden.steorra.core.network.bedrock.packet;

public record MoveActorAbsolutePacket(long runtimeId, float x, float y, float z, float yaw, boolean grounded) implements BedrockPacket {
    public MoveActorAbsolutePacket(long runtimeId, float x, float y, float z, float yaw) {
        this(runtimeId, x, y, z, yaw, true);
    }

    @Override public int packetId() { return 0x12; }
}
