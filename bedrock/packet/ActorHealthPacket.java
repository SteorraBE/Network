package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record ActorHealthPacket(long runtimeId, int health, int maxHealth) implements BedrockPacket {
    @Override public int packetId() { return BedrockProtocol.UPDATE_ATTRIBUTES_PACKET; }
}
