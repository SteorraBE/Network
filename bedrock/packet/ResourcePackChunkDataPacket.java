package com.jaiden.steorra.core.network.bedrock.packet;

public record ResourcePackChunkDataPacket(String packId, int chunk, long offset,
                                          byte[] bytes) implements BedrockPacket {
    public ResourcePackChunkDataPacket { bytes = bytes.clone(); }
    @Override public int packetId() { return 0x53; }
}
