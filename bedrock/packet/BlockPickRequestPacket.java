package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import com.jaiden.steorra.api.world.BlockPosition;

public record BlockPickRequestPacket(BlockPosition position, boolean withData, int hotbarSize) implements BedrockPacket {
    @Override public int packetId() { return BedrockProtocol.BLOCK_PICK_REQUEST_PACKET; }
}
