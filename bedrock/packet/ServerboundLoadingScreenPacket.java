package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record ServerboundLoadingScreenPacket(int type, Integer loadingScreenId) implements BedrockPacket {
    public static final int TYPE_UNKNOWN = 0;
    public static final int TYPE_START_LOADING_SCREEN = 1;
    public static final int TYPE_END_LOADING_SCREEN = 2;

    public ServerboundLoadingScreenPacket {
        if (type < TYPE_UNKNOWN || type > TYPE_END_LOADING_SCREEN) {
            throw new IllegalArgumentException("Unknown ServerboundLoadingScreen type " + type);
        }
    }

    @Override
    public int packetId() {
        return BedrockProtocol.SERVERBOUND_LOADING_SCREEN_PACKET;
    }
}
