package com.jaiden.steorra.core.network.bedrock.packet;

public record ResourcePackDataInfoPacket(String packId, int chunkSize, int chunkCount,
                                         long size, String sha256) implements BedrockPacket {
    @Override public int packetId() { return 0x52; }
}
