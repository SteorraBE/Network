package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record DisconnectPacket(String message) implements BedrockPacket {
    @Override public int packetId() { return BedrockProtocol.DISCONNECT_PACKET; }
}
