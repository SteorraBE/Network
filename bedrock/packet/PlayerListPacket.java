package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

import java.util.List;
import java.util.UUID;

public record PlayerListPacket(List<Entry> entries, boolean adding) implements BedrockPacket {
    public PlayerListPacket {
        entries = List.copyOf(entries);
    }

    @Override
    public int packetId() {
        return BedrockProtocol.PLAYER_LIST_PACKET;
    }

    public record Entry(UUID uuid, long uniqueId, String username, String xuid, PlayerSkinPacket.Skin skin) {
        public Entry(UUID uuid, long uniqueId, String username, String xuid) {
            this(uuid, uniqueId, username, xuid, null);
        }
    }
}
