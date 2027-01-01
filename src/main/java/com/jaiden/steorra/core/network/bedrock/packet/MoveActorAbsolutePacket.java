package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record MoveActorAbsolutePacket(long runtimeId, float x, float y, float z, float yaw, boolean grounded) implements BedrockPacket {
    public MoveActorAbsolutePacket(long runtimeId, float x, float y, float z, float yaw) {
        this(runtimeId, x, y, z, yaw, true);
    }

    @Override public int packetId() { return BedrockProtocol.MOVE_ACTOR_ABSOLUTE_PACKET; }
}
