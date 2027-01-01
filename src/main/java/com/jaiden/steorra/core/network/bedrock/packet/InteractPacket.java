package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record InteractPacket(int action, long targetRuntimeId, Position position) implements BedrockPacket {
    public static final int ACTION_INVALID = 0;
    public static final int ACTION_STOP_RIDING = 3;
    public static final int ACTION_INTERACT_UPDATE = 4;
    public static final int ACTION_NPC_OPEN = 5;
    public static final int ACTION_OPEN_INVENTORY = 6;

    public InteractPacket {
        switch (action) {
            case ACTION_INVALID, ACTION_STOP_RIDING, ACTION_INTERACT_UPDATE, ACTION_NPC_OPEN, ACTION_OPEN_INVENTORY -> { }
            default -> throw new IllegalArgumentException("Unknown Interact action " + action);
        }
    }

    @Override
    public int packetId() {
        return BedrockProtocol.INTERACT_PACKET;
    }

    @Deprecated
    public Position mousePosition() {
        return position;
    }

    public record Position(float x, float y, float z) {}
}
