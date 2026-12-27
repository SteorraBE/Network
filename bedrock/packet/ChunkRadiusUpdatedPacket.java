package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record ChunkRadiusUpdatedPacket(int radius) implements BedrockPacket {
    @Override
    public int packetId() {
        return BedrockProtocol.CHUNK_RADIUS_UPDATED_PACKET;
    }
}
