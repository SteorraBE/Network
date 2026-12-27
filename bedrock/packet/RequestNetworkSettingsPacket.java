package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record RequestNetworkSettingsPacket(int protocolVersion) implements BedrockPacket {
    @Override
    public int packetId() {
        return BedrockProtocol.REQUEST_NETWORK_SETTINGS_PACKET;
    }
}
