package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record PlayerExperiencePacket(long runtimeEntityId, long tick, int level, float progress, int maxLevel) implements BedrockPacket {
    @Override
    public int packetId() { return BedrockProtocol.UPDATE_ATTRIBUTES_PACKET; }
}
