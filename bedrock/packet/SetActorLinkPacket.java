package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record SetActorLinkPacket(
        long targetAUniqueId,
        long targetBUniqueId,
        int type,
        boolean immediate,
        boolean passengerInitiated,
        float vehicleAngularVelocity
) implements BedrockPacket {
    public SetActorLinkPacket {
        if ((type & ~0xFF) != 0) {
            throw new IllegalArgumentException("Actor link type must fit uint8");
        }
    }

    @Override
    public int packetId() {
        return BedrockProtocol.SET_ACTOR_LINK_PACKET;
    }
}
