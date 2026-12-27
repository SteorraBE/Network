package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record SetTimePacket(int time) implements BedrockPacket {
    @Override
    public int packetId() {
        return BedrockProtocol.SET_TIME_PACKET;
    }
}
