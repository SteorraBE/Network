package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record LevelEventPacket(
        int eventId,
        float positionX,
        float positionY,
        float positionZ,
        int data
) implements BedrockPacket {
    public static final int PARTICLE_DESTROY_BLOCK = 2001;
    public static final int START_RAIN = 3001;
    public static final int START_THUNDER = 3002;
    public static final int STOP_RAIN = 3003;
    public static final int STOP_THUNDER = 3004;
    public static final int POTION_SPLASH = 2002;
    public static final int BLOCK_START_BREAK = 3600;
    public static final int BLOCK_STOP_BREAK = 3601;
    public static final int BLOCK_BREAK_SPEED = 3602;

    public LevelEventPacket {
        if (!Float.isFinite(positionX) || !Float.isFinite(positionY) || !Float.isFinite(positionZ)) {
            throw new IllegalArgumentException("LevelEvent position must be finite");
        }
    }

    @Override
    public int packetId() {
        return BedrockProtocol.LEVEL_EVENT_PACKET;
    }
}
