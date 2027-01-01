package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record AddActorPacket(long runtimeId, String identifier, float x, float y, float z, float yaw,
                             float width, float height, float health, float maxHealth, boolean baby,
                             boolean inLove, long ownerId) implements BedrockPacket {
    public AddActorPacket(long runtimeId, String identifier, float x, float y, float z, float yaw,
                          float width, float height, float health, float maxHealth, boolean baby, boolean inLove) {
        this(runtimeId, identifier, x, y, z, yaw, width, height, health, maxHealth, baby, inLove, 0);
    }

    @Override public int packetId() { return BedrockProtocol.ADD_ACTOR_PACKET; }
}
