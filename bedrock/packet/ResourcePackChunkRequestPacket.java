package com.jaiden.steorra.core.network.bedrock.packet;

public record ResourcePackChunkRequestPacket(String packId, int chunk) implements BedrockPacket {
    @Override public int packetId() { return 0x54; }
}
