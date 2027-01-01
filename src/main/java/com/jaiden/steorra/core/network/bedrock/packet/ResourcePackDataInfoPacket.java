package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record ResourcePackDataInfoPacket(String packId, int chunkSize, int chunkCount,
                                         long size, String sha256) implements BedrockPacket {
    @Override public int packetId() { return BedrockProtocol.RESOURCE_PACK_DATA_INFO_PACKET; }
}
