package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record PacketViolationWarningPacket(int type, int severity, int offendingPacketId, String context)
        implements BedrockPacket {
    @Override
    public int packetId() {
        return BedrockProtocol.PACKET_VIOLATION_WARNING_PACKET;
    }
}
