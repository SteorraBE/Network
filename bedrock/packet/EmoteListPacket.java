package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import java.util.List;
import java.util.UUID;

public record EmoteListPacket(long runtimeId, List<UUID> emotes) implements BedrockPacket {
    public EmoteListPacket {
        emotes = List.copyOf(emotes);
        if (emotes.size() > 6) throw new IllegalArgumentException("Too many emotes");
    }
    @Override public int packetId() { return BedrockProtocol.EMOTE_LIST_PACKET; }
}
