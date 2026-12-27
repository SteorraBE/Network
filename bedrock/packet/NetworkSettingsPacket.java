package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record NetworkSettingsPacket(
        int compressionThreshold,
        int compressionAlgorithm,
        boolean clientThrottleEnabled,
        int clientThrottleThreshold,
        float clientThrottleScalar
) implements BedrockPacket {
    @Override
    public int packetId() {
        return BedrockProtocol.NETWORK_SETTINGS_PACKET;
    }
}
