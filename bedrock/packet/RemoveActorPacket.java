package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record RemoveActorPacket(long uniqueId) implements BedrockPacket {
    @Override
    public int packetId() {
        return BedrockProtocol.REMOVE_ACTOR_PACKET;
    }
}
