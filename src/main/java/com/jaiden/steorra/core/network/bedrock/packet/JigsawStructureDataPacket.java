package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.api.nbt.CompoundTag;
import com.jaiden.steorra.api.nbt.ListTag;
import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record JigsawStructureDataPacket(CompoundTag structureData) implements BedrockPacket {
    private static final JigsawStructureDataPacket EMPTY = new JigsawStructureDataPacket(CompoundTag.builder()
            .put("processors", ListTag.empty())
            .put("template_pools", ListTag.empty())
            .put("jigsaws", ListTag.empty())
            .put("structure_sets", ListTag.empty())
            .build());

    public static JigsawStructureDataPacket empty() {
        return EMPTY;
    }

    @Override
    public int packetId() {
        return BedrockProtocol.JIGSAW_STRUCTURE_DATA_PACKET;
    }
}
