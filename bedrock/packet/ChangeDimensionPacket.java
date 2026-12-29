package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record ChangeDimensionPacket(int dimensionId, float x, float y, float z,
                                    boolean respawn, Integer loadingScreenId) implements BedrockPacket {
    public ChangeDimensionPacket(int dimensionId, float x, float y, float z, boolean respawn) {
        this(dimensionId, x, y, z, respawn, null);
    }

    public ChangeDimensionPacket {
        if (dimensionId < 0 || dimensionId > 2 || !Float.isFinite(x) || !Float.isFinite(y)
                || !Float.isFinite(z)) throw new IllegalArgumentException("Invalid dimension transfer");
    }

    @Override public int packetId() { return BedrockProtocol.CHANGE_DIMENSION_PACKET; }
}
