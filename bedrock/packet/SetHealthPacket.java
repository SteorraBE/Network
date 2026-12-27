package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record SetHealthPacket(int health) implements BedrockPacket {
    @Override
    public int packetId() {
        return BedrockProtocol.SET_HEALTH_PACKET;
    }
}
