package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockBinary;
import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record SetSpawnPositionPacket(
        int spawnPositionType,
        BedrockBinary.BlockPosition blockPosition,
        int dimensionType,
        BedrockBinary.BlockPosition spawnBlockPosition
) implements BedrockPacket {
    public SetSpawnPositionPacket {
        if (blockPosition == null || spawnBlockPosition == null) {
            throw new IllegalArgumentException("Spawn positions cannot be null");
        }
    }

    @Override
    public int packetId() {
        return BedrockProtocol.SET_SPAWN_POSITION_PACKET;
    }
}
