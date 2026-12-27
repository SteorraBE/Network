package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record VoxelShapesPacket() implements BedrockPacket {
    @Override
    public int packetId() {
        return BedrockProtocol.VOXEL_SHAPES_PACKET;
    }
}
