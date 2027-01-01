package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record SetCommandsEnabledPacket(boolean enabled) implements BedrockPacket {
    @Override
    public int packetId() {
        return BedrockProtocol.SET_COMMANDS_ENABLED_PACKET;
    }
}
