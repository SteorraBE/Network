package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockBinary;
import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

import java.util.List;

public record BiomeDefinitionListPacket() implements BedrockPacket {
    private static final List<Definition> DEFINITIONS = List.of(
            new Definition(0, "ocean", .5F, .5F, -1F, .1F, 0xA51787D4, true),
            new Definition(1, "plains", .8F, .4F, .125F, .05F, 0xA544AFF5, true),
            new Definition(2, "desert", 2F, 0F, .125F, .05F, 0xA532A598, false),
            new Definition(3, "extreme_hills", .2F, .3F, 1F, .5F, 0xA51E97F2, true),
            new Definition(4, "forest", .7F, .8F, .1F, .2F, 0xA51E97F2, true),
            new Definition(5, "taiga", .25F, .8F, .2F, .2F, 0xA51E97F2, true),
            new Definition(6, "swampland", .8F, .9F, .1F, .2F, 0xA5617B64, true),
            new Definition(7, "river", .5F, .5F, -.5F, 0F, 0xA51787D4, true),
            new Definition(8, "hell", 2F, 0F, .1F, .2F, 0xA51787D4, false),
            new Definition(9, "the_end", .5F, .5F, .1F, .2F, 0xA51787D4, true),
            new Definition(11, "frozen_river", 0F, .5F, -.5F, 0F, 0xA514559B, true),
            new Definition(12, "ice_plains", 0F, .5F, .125F, .05F, 0xA514559B, true),
            new Definition(14, "mushroom_island", .9F, 1F, .1F, .2F, 0xA51E97F2, true),
            new Definition(16, "beach", .8F, .4F, 0F, .025F, 0xA5157CAB, true),
            new Definition(21, "jungle", .95F, .9F, .1F, .2F, 0xA51E97F2, true),
            new Definition(23, "jungle_edge", .95F, .8F, .1F, .2F, 0xA51E97F2, true),
            new Definition(24, "deep_ocean", .5F, .5F, -1.8F, .1F, 0xA51787D4, true),
            new Definition(25, "stone_beach", .2F, .3F, 0F, .025F, 0xA51E97F2, true),
            new Definition(26, "cold_beach", .05F, .3F, 0F, .025F, 0xA514559B, true),
            new Definition(27, "birch_forest", .6F, .6F, .1F, .2F, 0xA51E97F2, true),
            new Definition(29, "roofed_forest", .7F, .8F, .1F, .2F, 0xA51E97F2, true),
            new Definition(30, "cold_taiga", -.5F, .4F, .1F, .2F, 0xA514559B, true),
            new Definition(32, "mega_taiga", .3F, .8F, .1F, .2F, 0xA51E97F2, true),
            new Definition(34, "extreme_hills_plus_trees", .2F, .3F, 1F, .5F, 0xA51E97F2, true),
            new Definition(35, "savanna", 1.2F, 0F, .1F, .2F, 0xA51E97F2, false),
            new Definition(36, "savanna_plateau", 1F, 0F, .1F, .2F, 0xA51E97F2, false),
            new Definition(37, "mesa", 2F, 0F, .1F, .2F, 0xA51E97F2, false),
            new Definition(38, "mesa_plateau_stone", 2F, 0F, .1F, .2F, 0xA51E97F2, false),
            new Definition(40, "warm_ocean", .5F, .5F, -1F, .1F, 0xA543D5EE, true),
            new Definition(42, "lukewarm_ocean", .5F, .5F, -1F, .1F, 0xA545ADF2, true),
            new Definition(43, "deep_lukewarm_ocean", .5F, .5F, -1.8F, .1F, 0xA545ADF2, true),
            new Definition(44, "cold_ocean", .5F, .5F, -1F, .1F, 0xA5366AC4, true),
            new Definition(45, "deep_cold_ocean", .5F, .5F, -1.8F, .1F, 0xA5366AC4, true),
            new Definition(46, "frozen_ocean", 0F, .5F, -1F, .1F, 0xA514559B, true),
            new Definition(47, "deep_frozen_ocean", 0F, .5F, -1.8F, .1F, 0xA514559B, true),
            new Definition(48, "bamboo_jungle", .95F, .9F, .1F, .2F, 0xA51E97F2, true),
            new Definition(132, "flower_forest", .7F, .8F, .1F, .2F, 0xA51E97F2, true),
            new Definition(182, "jagged_peaks", -.7F, .9F, 1F, .5F, 0xA514559B, true),
            new Definition(183, "frozen_peaks", -.7F, .9F, 1F, .5F, 0xA514559B, true),
            new Definition(184, "snowy_slopes", -.3F, .9F, .1F, .2F, 0xA514559B, true),
            new Definition(185, "grove", -.2F, .8F, .1F, .2F, 0xA514559B, true),
            new Definition(186, "meadow", .5F, .8F, .1F, .2F, 0xA51E97F2, true),
            new Definition(187, "lush_caves", .5F, .5F, .1F, .2F, 0xA53A7A6A, true),
            new Definition(188, "dripstone_caves", .8F, .4F, .1F, .2F, 0xA544AFF5, true),
            new Definition(189, "stony_peaks", 1F, .3F, 1F, .5F, 0xA51E97F2, true),
            new Definition(191, "mangrove_swamp", .8F, .9F, .1F, .2F, 0xA53A7A6A, true),
            new Definition(192, "cherry_grove", .5F, .8F, .1F, .2F, 0xA51E97F2, true));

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
            output.writeShortLE(biome.id());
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

    private record Definition(int id, String name, float temperature, float downfall, float depth, float scale,
                              int waterColor, boolean rain) {}
}
