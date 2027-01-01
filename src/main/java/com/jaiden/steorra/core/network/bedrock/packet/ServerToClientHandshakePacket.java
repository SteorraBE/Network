package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record ServerToClientHandshakePacket(String jwt) implements BedrockPacket {
    @Override
    public int packetId() {
        return BedrockProtocol.SERVER_TO_CLIENT_HANDSHAKE_PACKET;
    }
}
