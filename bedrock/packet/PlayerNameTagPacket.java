package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record PlayerNameTagPacket(long runtimeId, String text, long tick) implements BedrockPacket {
    @Override public int packetId() { return BedrockProtocol.SET_ACTOR_DATA_PACKET; }
}
