package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record PlayStatusPacket(int status) implements BedrockPacket {
    public static final int LOGIN_SUCCESS = 0;
    public static final int LOGIN_FAILED_CLIENT_OLD = 1;
    public static final int LOGIN_FAILED_SERVER_OLD = 2;
    public static final int PLAYER_SPAWN = 3;

    @Override
    public int packetId() {
        return BedrockProtocol.PLAY_STATUS_PACKET;
    }
}
