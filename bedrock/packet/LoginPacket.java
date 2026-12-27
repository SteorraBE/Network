package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record LoginPacket(
        int protocolVersion,
        String authInfoJson,
        String clientDataJwt
) implements BedrockPacket {
    @Override
    public int packetId() {
        return BedrockProtocol.LOGIN_PACKET;
    }
}
