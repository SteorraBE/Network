package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record NetworkChunkPublisherUpdatePacket(
        int blockX,
        int blockY,
        int blockZ,
        int radiusBlocks
) implements BedrockPacket {
    public NetworkChunkPublisherUpdatePacket {
        if (radiusBlocks < 0) {
            throw new IllegalArgumentException("radiusBlocks must be non-negative");
        }
    }

    @Override
    public int packetId() {
        return BedrockProtocol.NETWORK_CHUNK_PUBLISHER_UPDATE_PACKET;
    }
}
