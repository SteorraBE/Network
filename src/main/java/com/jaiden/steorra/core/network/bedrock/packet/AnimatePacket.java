package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record AnimatePacket(int action, long actorRuntimeId, float data, String swingSource, int hand)
        implements BedrockPacket {
    public static final int NO_ACTION = 0;
    public static final int SWING = 1;
    public static final int WAKE_UP = 3;
    public static final int CRITICAL_HIT = 4;
    public static final int MAGIC_CRITICAL_HIT = 5;
    public static final int MAIN_HAND = 0;
    public static final int OFF_HAND = 1;

    public AnimatePacket {
        switch (action) {
            case NO_ACTION, SWING, WAKE_UP, CRITICAL_HIT, MAGIC_CRITICAL_HIT -> { }
            default -> throw new IllegalArgumentException("Unknown Animate action " + action);
        }
        if (hand != MAIN_HAND && hand != OFF_HAND) {
            throw new IllegalArgumentException("Unknown Animate hand " + hand);
        }
        if (!Float.isFinite(data)) throw new IllegalArgumentException("Animate data must be finite");
    }

    @Override
    public int packetId() {
        return BedrockProtocol.ANIMATE_PACKET;
    }
}
