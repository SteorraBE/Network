package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockBinary;
import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record UpdateBlockPacket(
        BedrockBinary.BlockPosition blockPosition,
        int blockRuntimeId,
        int flags,
        int layer
) implements BedrockPacket {
    public static final int FLAG_NONE = 0;
    public static final int FLAG_NEIGHBORS = 1;
    public static final int FLAG_NETWORK = 1 << 1;
    public static final int FLAG_NO_GRAPHIC = 1 << 2;
    public static final int FLAG_PRIORITY = 1 << 3;

    public static final int DATA_LAYER_NORMAL = 0;
    public static final int DATA_LAYER_LIQUID = 1;

    public UpdateBlockPacket {
        if (blockPosition == null) {
            throw new IllegalArgumentException("UpdateBlock position cannot be null");
        }
        if (flags < 0) {
            throw new IllegalArgumentException("UpdateBlock flags cannot be negative");
        }
        if (layer < 0) {
            throw new IllegalArgumentException("UpdateBlock layer cannot be negative");
        }
    }

    @Override
    public int packetId() {
        return BedrockProtocol.UPDATE_BLOCK_PACKET;
    }
}
