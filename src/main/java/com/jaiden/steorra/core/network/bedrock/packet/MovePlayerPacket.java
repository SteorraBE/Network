package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record MovePlayerPacket(
        long playerRuntimeId,
        float positionX,
        float positionY,
        float positionZ,
        float pitch,
        float yaw,
        float yHeadRotation,
        PositionMode positionMode,
        boolean onGround,
        long ridingRuntimeId,
        TeleportData teleportData,
        long tick
) implements BedrockPacket {
    public MovePlayerPacket {
        if (positionMode == null) {
            throw new IllegalArgumentException("positionMode cannot be null");
        }
        if (positionMode != PositionMode.TELEPORT && teleportData != null) {
            throw new IllegalArgumentException("teleportData is only valid in Teleport mode");
        }
    }

    @Override
    public int packetId() {
        return BedrockProtocol.MOVE_PLAYER_PACKET;
    }

    public enum PositionMode {
        NORMAL(0),
        RESPAWN(1),
        TELEPORT(2),
        ONLY_HEAD_ROTATION(3);

        private final int wireValue;

        PositionMode(int wireValue) {
            this.wireValue = wireValue;
        }

        public int wireValue() {
            return wireValue;
        }

        public static PositionMode fromWireValue(int wireValue) {
            return switch (wireValue) {
                case 0 -> NORMAL;
                case 1 -> RESPAWN;
                case 2 -> TELEPORT;
                case 3 -> ONLY_HEAD_ROTATION;
                default -> throw new IllegalArgumentException("Unknown MovePlayer position mode " + wireValue);
            };
        }
    }

    public record TeleportData(int cause, int sourceActorType) {}
}
