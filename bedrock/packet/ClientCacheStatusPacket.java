package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record ClientCacheStatusPacket(boolean supported) implements BedrockPacket {
    @Override
    public int packetId() {
        return BedrockProtocol.CLIENT_CACHE_STATUS_PACKET;
    }
}
