package com.jaiden.steorra.core.network.bedrock.world;

import com.jaiden.steorra.api.block.BlockStateRegistry;
import com.jaiden.steorra.api.world.chunk.PaletteStorage;
import com.jaiden.steorra.core.network.bedrock.BedrockBinary;
import com.jaiden.steorra.core.network.bedrock.registry.BedrockBlockRuntimeRegistry;
import io.netty.buffer.ByteBuf;

import java.util.List;
import java.util.Objects;

public final class BedrockPalettedStorageSerializer2169 {
    private BedrockPalettedStorageSerializer2169() {}

    public static void writeBlockStorage(ByteBuf output,
                                         PaletteStorage storage,
                                         BlockStateRegistry blockStates,
                                         BedrockBlockRuntimeRegistry runtimeIds) {
        Objects.requireNonNull(blockStates, "blockStates");
        Objects.requireNonNull(runtimeIds, "runtimeIds");
        writeHeaderAndWords(output, storage);
        List<Integer> palette = storage.palette();
        if (storage.bitsPerEntry() != 0) BedrockBinary.writeVarInt(output, palette.size());
        for (int internalStateId : palette) {
            int runtimeId = runtimeIds.runtimeId(blockStates.state(internalStateId));
            BedrockBinary.writeVarInt(output, runtimeId);
        }
    }

    public static void writeBiomeStorage(ByteBuf output, PaletteStorage storage) {
        writeHeaderAndWords(output, storage);
        List<Integer> palette = storage.palette();
        if (storage.bitsPerEntry() != 0) BedrockBinary.writeVarInt(output, palette.size());
        for (int biomeId : palette) BedrockBinary.writeVarInt(output, biomeId);
    }

    private static void writeHeaderAndWords(ByteBuf output, PaletteStorage storage) {
        Objects.requireNonNull(output, "output");
        Objects.requireNonNull(storage, "storage");

        output.writeByte((storage.bitsPerEntry() << 1) | 1);
        for (int word : storage.words()) output.writeIntLE(word);
    }
}
