package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record ResourcePackChunkRequestPacket(String packId, int chunk) implements BedrockPacket {
    @Override public int packetId() { return BedrockProtocol.RESOURCE_PACK_CHUNK_REQUEST_PACKET; }
}
