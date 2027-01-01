package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record DeathInfoPacket(String message) implements BedrockPacket {
    @Override public int packetId() { return BedrockProtocol.DEATH_INFO_PACKET; }
}
