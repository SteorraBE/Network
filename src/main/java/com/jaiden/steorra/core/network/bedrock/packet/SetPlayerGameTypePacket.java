package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record SetPlayerGameTypePacket(int gameType) implements BedrockPacket {
    @Override
    public int packetId() {
        return BedrockProtocol.SET_PLAYER_GAME_TYPE_PACKET;
    }
}
