package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record NetworkStackLatencyPacket(long timestamp, boolean fromServer) implements BedrockPacket {
    @Override
    public int packetId() {
        return BedrockProtocol.NETWORK_STACK_LATENCY_PACKET;
    }
}
