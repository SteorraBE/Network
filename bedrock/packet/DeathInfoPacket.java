package com.jaiden.steorra.core.network.bedrock.packet;

public record DeathInfoPacket(String message) implements BedrockPacket {
    @Override public int packetId() { return 0xBD; }
}
