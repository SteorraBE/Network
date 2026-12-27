package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record RespawnPacket(
        float positionX,
        float positionY,
        float positionZ,
        int state,
        long playerRuntimeId
) implements BedrockPacket {
    public static final int SEARCHING_FOR_SPAWN = 0;
    public static final int READY_TO_SPAWN = 1;
    public static final int CLIENT_READY_TO_SPAWN = 2;

    public RespawnPacket {
        if ((state & ~0xFF) != 0) {
            throw new IllegalArgumentException("Respawn state must fit uint8");
        }
    }

    @Override
    public int packetId() {
        return BedrockProtocol.RESPAWN_PACKET;
    }
}
