package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record PassiveActorDataPacket(long runtimeId, float width, float height, boolean baby, boolean inLove)
        implements BedrockPacket {
    @Override public int packetId() { return BedrockProtocol.SET_ACTOR_DATA_PACKET; }
}
