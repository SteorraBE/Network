package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record RequestChunkRadiusPacket(int radius, int maxRadius) implements BedrockPacket {
    @Override
    public int packetId() {
        return BedrockProtocol.REQUEST_CHUNK_RADIUS_PACKET;
    }
}
