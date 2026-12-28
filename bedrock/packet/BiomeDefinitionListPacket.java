package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockBinary;
import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

import java.util.List;

public record BiomeDefinitionListPacket() implements BedrockPacket {
    private static final int VANILLA_BIOME_ID = 0xFFFF;
    private static final List<Definition> DEFINITIONS = List.of(
            new Definition("ocean", .5F, .5F, -1F, .1F, 0xA51787D4, true),
            new Definition("plains", .8F, .4F, .125F, .05F, 0xA544AFF5, true),
            new Definition("desert", 2F, 0F, .125F, .05F, 0xA532A598, false),
            new Definition("extreme_hills", .2F, .3F, 1F, .5F, 0xA51E97F2, true),
            new Definition("forest", .7F, .8F, .1F, .2F, 0xA51E97F2, true),
            new Definition("taiga", .25F, .8F, .2F, .2F, 0xA51E97F2, true),
            new Definition("swampland", .8F, .9F, .1F, .2F, 0xA5617B64, true),
            new Definition("river", .5F, .5F, -.5F, 0F, 0xA51787D4, true),
            new Definition("hell", 2F, 0F, .1F, .2F, 0xA51787D4, false),
            new Definition("the_end", .5F, .5F, .1F, .2F, 0xA51787D4, true),
            new Definition("frozen_river", 0F, .5F, -.5F, 0F, 0xA514559B, true),
            new Definition("ice_plains", 0F, .5F, .125F, .05F, 0xA514559B, true),
            new Definition("mushroom_island", .9F, 1F, .1F, .2F, 0xA51E97F2, true),
            new Definition("beach", .8F, .4F, 0F, .025F, 0xA5157CAB, true),
            new Definition("jungle", .95F, .9F, .1F, .2F, 0xA51E97F2, true),
            new Definition("jungle_edge", .95F, .8F, .1F, .2F, 0xA51E97F2, true),
            new Definition("deep_ocean", .5F, .5F, -1.8F, .1F, 0xA51787D4, true),
            new Definition("stone_beach", .2F, .3F, 0F, .025F, 0xA51E97F2, true),
            new Definition("cold_beach", .05F, .3F, 0F, .025F, 0xA514559B, true),
            new Definition("birch_forest", .6F, .6F, .1F, .2F, 0xA51E97F2, true),
            new Definition("roofed_forest", .7F, .8F, .1F, .2F, 0xA51E97F2, true),
            new Definition("cold_taiga", -.5F, .4F, .1F, .2F, 0xA514559B, true),
            new Definition("mega_taiga", .3F, .8F, .1F, .2F, 0xA51E97F2, true),
            new Definition("extreme_hills_plus_trees", .2F, .3F, 1F, .5F, 0xA51E97F2, true),
            new Definition("savanna", 1.2F, 0F, .1F, .2F, 0xA51E97F2, false),
            new Definition("savanna_plateau", 1F, 0F, .1F, .2F, 0xA51E97F2, false),
            new Definition("mesa", 2F, 0F, .1F, .2F, 0xA51E97F2, false),
            new Definition("mesa_plateau_stone", 2F, 0F, .1F, .2F, 0xA51E97F2, false),
            new Definition("warm_ocean", .5F, .5F, -1F, .1F, 0xA543D5EE, true),
            new Definition("lukewarm_ocean", .5F, .5F, -1F, .1F, 0xA545ADF2, true),
            new Definition("deep_lukewarm_ocean", .5F, .5F, -1.8F, .1F, 0xA545ADF2, true),
            new Definition("cold_ocean", .5F, .5F, -1F, .1F, 0xA5366AC4, true),
            new Definition("deep_cold_ocean", .5F, .5F, -1.8F, .1F, 0xA5366AC4, true),
            new Definition("frozen_ocean", 0F, .5F, -1F, .1F, 0xA514559B, true),
            new Definition("deep_frozen_ocean", 0F, .5F, -1.8F, .1F, 0xA514559B, true),
            new Definition("bamboo_jungle", .95F, .9F, .1F, .2F, 0xA51E97F2, true),
            new Definition("flower_forest", .7F, .8F, .1F, .2F, 0xA51E97F2, true),
            new Definition("jagged_peaks", -.7F, .9F, 1F, .5F, 0xA514559B, true),
            new Definition("frozen_peaks", -.7F, .9F, 1F, .5F, 0xA514559B, true),
            new Definition("snowy_slopes", -.3F, .9F, .1F, .2F, 0xA514559B, true),
            new Definition("grove", -.2F, .8F, .1F, .2F, 0xA514559B, true),
            new Definition("meadow", .5F, .8F, .1F, .2F, 0xA51E97F2, true),
            new Definition("lush_caves", .5F, .5F, .1F, .2F, 0xA53A7A6A, true),
            new Definition("dripstone_caves", .8F, .4F, .1F, .2F, 0xA544AFF5, true),
            new Definition("stony_peaks", 1F, .3F, 1F, .5F, 0xA51E97F2, true),
            new Definition("mangrove_swamp", .8F, .9F, .1F, .2F, 0xA53A7A6A, true),
            new Definition("cherry_grove", .5F, .8F, .1F, .2F, 0xA51E97F2, true));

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
            output.writeShortLE(VANILLA_BIOME_ID);
            output.writeFloatLE(biome.temperature()).writeFloatLE(biome.downfall()).writeFloatLE(0);
            output.writeFloatLE(biome.depth()).writeFloatLE(biome.scale());
            output.writeIntLE(biome.waterColor()).writeBoolean(biome.rain());
            boolean snowy = biome.temperature() < .15F;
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
