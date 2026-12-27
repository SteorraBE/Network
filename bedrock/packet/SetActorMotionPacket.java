package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record SetActorMotionPacket(
        long targetRuntimeId,
        float motionX,
        float motionY,
        float motionZ,
        long tick
) implements BedrockPacket {
    @Override
    public int packetId() {
        return BedrockProtocol.SET_ACTOR_MOTION_PACKET;
    }
}
