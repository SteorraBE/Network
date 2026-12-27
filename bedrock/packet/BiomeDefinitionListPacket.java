package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockBinary;
import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

import java.util.List;

public record BiomeDefinitionListPacket() implements BedrockPacket {
    private static final List<Definition> DEFINITIONS = List.of(
            new Definition("ocean", 0.5F, 0.5F, -1F, 0.1F, 0xA51787D4, true),
            new Definition("plains", 0.8F, 0.4F, 0.125F, 0.05F, 0xA544AFF5, true),
            new Definition("desert", 2F, 0F, 0.125F, 0.05F, 0xA532A598, false),
            new Definition("extreme_hills", 0.2F, 0.3F, 1F, 0.5F, 0xA51E97F2, true),
            new Definition("taiga", 0.25F, 0.8F, 0.2F, 0.2F, 0xA51E97F2, true),
            new Definition("river", 0.5F, 0.5F, -0.5F, 0F, 0xA51787D4, true),
            new Definition("hell", 2F, 0F, 0.1F, 0.2F, 0xA51787D4, false),
            new Definition("the_end", 0.5F, 0.5F, 0.1F, 0.2F, 0xA51787D4, false),
            new Definition("forest", 0.7F, 0.8F, 0.1F, 0.2F, 0xA51E97F2, true),
            new Definition("ice_plains", 0F, 0.5F, 0.125F, 0.05F, 0xA514559B, true),
            new Definition("beach", 0.8F, 0.4F, 0F, 0.025F, 0xA5157CAB, true));

    @Override
    public int packetId() {
        return BedrockProtocol.BIOME_DEFINITION_LIST_PACKET;
    }

    static ByteBuf encode() {
        ByteBuf output = Unpooled.buffer();
        BedrockBinary.writeUnsignedVarInt(output, DEFINITIONS.size());
        int overworldTag = DEFINITIONS.size();
        int frozenTag = overworldTag + 1;
        for (int index = 0; index < DEFINITIONS.size(); index++) {
            var biome = DEFINITIONS.get(index);
            output.writeShortLE(index);
            output.writeShortLE(0xFFFF);
            output.writeFloatLE(biome.temperature()).writeFloatLE(biome.downfall()).writeFloatLE(0);
            output.writeFloatLE(biome.depth()).writeFloatLE(biome.scale());
            output.writeIntLE(biome.waterColor()).writeBoolean(biome.rain());
            boolean snowy = biome.name().equals("ice_plains");
            output.writeBoolean(true);
            BedrockBinary.writeUnsignedVarInt(output, snowy ? 2 : 1);
            output.writeShortLE(switch (biome.name()) {
                case "hell" -> frozenTag + 1;
                case "the_end" -> frozenTag + 2;
                default -> overworldTag;
            });
            if (snowy) output.writeShortLE(frozenTag);
            output.writeBoolean(false);
        }
        BedrockBinary.writeUnsignedVarInt(output, DEFINITIONS.size() + 4);
        for (var biome : DEFINITIONS) BedrockBinary.writeString(output, "minecraft:" + biome.name());
        BedrockBinary.writeString(output, "overworld");
        BedrockBinary.writeString(output, "frozen");
        BedrockBinary.writeString(output, "nether");
        BedrockBinary.writeString(output, "the_end");
        return output;
    }

    private record Definition(String name, float temperature, float downfall, float depth, float scale,
                              int waterColor, boolean rain) {}
}
