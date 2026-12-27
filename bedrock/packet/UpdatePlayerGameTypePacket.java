package com.jaiden.steorra.core.network.bedrock.packet;

public record UpdatePlayerGameTypePacket(int gameMode, long entityUniqueId, long tick) implements BedrockPacket {
    @Override public int packetId() { return 0x97; }
}
