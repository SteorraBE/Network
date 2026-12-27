package com.jaiden.steorra.core.network.bedrock.registry;

import com.jaiden.steorra.api.block.BlockProperty;
import com.jaiden.steorra.api.block.BlockState;
import com.jaiden.steorra.api.nbt.ByteTag;
import com.jaiden.steorra.api.nbt.CompoundTag;
import com.jaiden.steorra.api.nbt.IntTag;
import com.jaiden.steorra.api.nbt.NbtFormat;
import com.jaiden.steorra.api.nbt.NbtIo;
import com.jaiden.steorra.api.nbt.NbtTag;
import com.jaiden.steorra.api.nbt.StringTag;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

public final class BedrockBlockStateNbtCodec {
    private static final int FNV_OFFSET_BASIS = 0x811c9dc5;
    private static final int FNV_PRIME = 0x01000193;

    private BedrockBlockStateNbtCodec() {}

    public static BedrockBlockStateDefinition decode(CompoundTag tag) {
        String identifier = tag.getString("name");
        CompoundTag statesTag = tag.getCompound("states");
        int version = tag.getInt("version");
        LinkedHashMap<String, Object> states = new LinkedHashMap<>();
        for (Map.Entry<String, NbtTag> entry : statesTag.value().entrySet()) {
            Object value = switch (entry.getValue()) {
                case ByteTag byteTag -> {
                    if (byteTag.value() != 0 && byteTag.value() != 1) {
                        throw new IllegalArgumentException("Unsupported non-boolean byte block-state value "
                                + byteTag.value() + " for " + entry.getKey());
                    }
                    yield byteTag.booleanValue();
                }
                case IntTag intTag -> intTag.value();
                case StringTag stringTag -> stringTag.value();
                default -> throw new IllegalArgumentException("Unsupported Bedrock block-state NBT value " + entry.getValue().type() + " for " + entry.getKey());
            };
            states.put(entry.getKey(), value);
        }
        return new BedrockBlockStateDefinition(identifier, states, version);
    }

    public static CompoundTag encode(BlockState state, int version) {
        return CompoundTag.builder()
                .putString("name", state.identifier())
                .put("states", encodeProperties(state))
                .putInt("version", version)
                .build();
    }

    static int networkHash(BlockState state) {
        if (state.identifier().equals("minecraft:unknown")) return -2;

        CompoundTag properties = new CompoundTag(new TreeMap<>(encodeProperties(state).value()));
        CompoundTag tag = CompoundTag.builder()
                .putString("name", state.identifier())
                .put("states", properties)
                .build();
        int hash = FNV_OFFSET_BASIS;
        for (byte value : NbtIo.writeUnnamed(tag, NbtFormat.LITTLE_ENDIAN)) {
            hash = (hash ^ Byte.toUnsignedInt(value)) * FNV_PRIME;
        }
        return hash;
    }

    private static CompoundTag encodeProperties(BlockState state) {
        CompoundTag.Builder states = CompoundTag.builder();
        for (BlockProperty<?> property : state.type().properties()) {
            states.put(property.name(), property.toNbt(state.get(property.name())));
        }
        return states.build();
    }
}
