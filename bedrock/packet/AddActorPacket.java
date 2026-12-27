package com.jaiden.steorra.core.network.bedrock.packet;

public record AddActorPacket(long runtimeId, String identifier, float x, float y, float z, float yaw,
                             float width, float height, float health, float maxHealth, boolean baby,
                             boolean inLove, long ownerId) implements BedrockPacket {
    public AddActorPacket(long runtimeId, String identifier, float x, float y, float z, float yaw,
                          float width, float height, float health, float maxHealth, boolean baby, boolean inLove) {
        this(runtimeId, identifier, x, y, z, yaw, width, height, health, maxHealth, baby, inLove, 0);
    }

    @Override public int packetId() { return 0x0D; }
}
