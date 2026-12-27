package com.jaiden.steorra.core.network.bedrock.packet;

public record MobEffectPacket(long runtimeId, int operation, int effect, int amplifier, int ticks, long tick)
        implements BedrockPacket {
    public static final int ADD = 1, UPDATE = 2, REMOVE = 3;
    @Override public int packetId() { return 0x1C; }
}
