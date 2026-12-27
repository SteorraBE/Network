package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import com.jaiden.steorra.core.player.PlayerHunger;

public record PlayerAttributesPacket(long runtimeEntityId, long tick, int health, PlayerHunger hunger, boolean includeMovement, float speed)
        implements BedrockPacket {
    public PlayerAttributesPacket(long runtimeEntityId, long tick, int health, PlayerHunger hunger, boolean includeMovement) {
        this(runtimeEntityId, tick, health, hunger, includeMovement, 0.1F);
    }

    @Override
    public int packetId() {
        return BedrockProtocol.UPDATE_ATTRIBUTES_PACKET;
    }
}
