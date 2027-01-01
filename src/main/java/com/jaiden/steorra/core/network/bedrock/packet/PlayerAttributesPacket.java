package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record PlayerAttributesPacket(long runtimeEntityId, long tick, int health, Hunger hunger, boolean includeMovement, float speed)
        implements BedrockPacket {
    public interface Hunger {
        int food();
        float saturation();
        float exhaustion();
    }

    public PlayerAttributesPacket(long runtimeEntityId, long tick, int health, Hunger hunger, boolean includeMovement) {
        this(runtimeEntityId, tick, health, hunger, includeMovement, 0.1F);
    }

    @Override
    public int packetId() {
        return BedrockProtocol.UPDATE_ATTRIBUTES_PACKET;
    }
}
