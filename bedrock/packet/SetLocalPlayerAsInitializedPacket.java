package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record SetLocalPlayerAsInitializedPacket(long runtimeEntityId) implements BedrockPacket {
    @Override
    public int packetId() {
        return BedrockProtocol.SET_LOCAL_PLAYER_AS_INITIALIZED_PACKET;
    }
}
