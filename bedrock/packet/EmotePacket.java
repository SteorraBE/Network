package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import java.util.UUID;

public record EmotePacket(long runtimeId, UUID emoteId, int durationTicks, String xuid, String platformId, int flags) implements BedrockPacket {
    public static final int SERVER = 1;
    public static final int MUTE_ANNOUNCEMENT = 2;
    @Override public int packetId() { return BedrockProtocol.EMOTE_PACKET; }
}
