package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

import java.util.UUID;

public record AddPlayerPacket(UUID uuid, String username, long runtimeId, long uniqueId,
                              float x, float y, float z, float pitch, float yaw, float headYaw,
                              int gameMode, PlayerActorDataPacket metadata, BedrockInventory.ItemStack heldItem)
        implements BedrockPacket {
    public AddPlayerPacket(UUID uuid, String username, long runtimeId, long uniqueId,
                           float x, float y, float z, float pitch, float yaw, float headYaw,
                           int gameMode, PlayerActorDataPacket metadata) {
        this(uuid, username, runtimeId, uniqueId, x, y, z, pitch, yaw, headYaw, gameMode, metadata,
                BedrockInventory.ItemStack.EMPTY);
    }
    @Override
    public int packetId() {
        return BedrockProtocol.ADD_PLAYER_PACKET;
    }
}
