package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record UpdatePlayerGameTypePacket(int gameMode, long entityUniqueId, long tick) implements BedrockPacket {
    @Override public int packetId() { return BedrockProtocol.UPDATE_PLAYER_GAME_TYPE_PACKET; }
}
