package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import com.jaiden.steorra.core.player.PlayerExperience;

public record PlayerExperiencePacket(long runtimeEntityId, long tick, PlayerExperience experience) implements BedrockPacket {
    @Override
    public int packetId() { return BedrockProtocol.UPDATE_ATTRIBUTES_PACKET; }
}
