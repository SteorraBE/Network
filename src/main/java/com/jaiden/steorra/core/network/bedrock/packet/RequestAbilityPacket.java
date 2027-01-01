package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record RequestAbilityPacket(int ability, int valueType, boolean enabled, float value) implements BedrockPacket {
    public static final int FLYING = 9;
    public static final int BOOLEAN = 1;
    @Override public int packetId() { return BedrockProtocol.REQUEST_ABILITY_PACKET; }
}
