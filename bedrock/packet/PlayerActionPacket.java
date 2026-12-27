package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockBinary;
import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record PlayerActionPacket(
        long playerRuntimeId,
        int action,
        BedrockBinary.BlockPosition blockPosition,
        BedrockBinary.BlockPosition resultPosition,
        int face
) implements BedrockPacket {
    public PlayerActionPacket {
        if (blockPosition == null || resultPosition == null) {
            throw new IllegalArgumentException("PlayerAction positions cannot be null");
        }
    }

    @Override
    public int packetId() {
        return BedrockProtocol.PLAYER_ACTION_PACKET;
    }
}
