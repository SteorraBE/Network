package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record ResourcePackChunkDataPacket(String packId, int chunk, long offset,
                                          byte[] bytes) implements BedrockPacket {
    public ResourcePackChunkDataPacket { bytes = bytes.clone(); }
    @Override public int packetId() { return BedrockProtocol.RESOURCE_PACK_CHUNK_DATA_PACKET; }
}
