package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record SetDifficultyPacket(int difficulty) implements BedrockPacket {
    @Override
    public int packetId() {
        return BedrockProtocol.SET_DIFFICULTY_PACKET;
    }
}
