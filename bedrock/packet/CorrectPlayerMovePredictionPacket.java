package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record CorrectPlayerMovePredictionPacket(float x, float y, float z, float pitch, float yaw,
                                                boolean onGround, long tick) implements BedrockPacket {
    @Override
    public int packetId() {
        return BedrockProtocol.CORRECT_PLAYER_MOVE_PREDICTION_PACKET;
    }
}
