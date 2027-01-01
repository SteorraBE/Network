package com.jaiden.steorra.core.network.bedrock.world;

import com.jaiden.steorra.core.network.bedrock.BedrockBinary;
import java.util.function.IntUnaryOperator;
import io.netty.buffer.ByteBuf;

import java.util.List;
import java.util.Objects;

public final class BedrockPalettedStorageSerializer {
    private BedrockPalettedStorageSerializer() {}

    public static void writeBlockStorage(ByteBuf output,
                                         ChunkView.Storage storage,
                                         IntUnaryOperator runtimeIds) {
        Objects.requireNonNull(runtimeIds, "runtimeIds");
        writeHeaderAndWords(output, storage);
        List<Integer> palette = storage.palette();
        if (storage.bitsPerEntry() != 0) BedrockBinary.writeVarInt(output, palette.size());
        for (int internalStateId : palette) {
            int runtimeId = runtimeIds.applyAsInt(internalStateId);
            BedrockBinary.writeVarInt(output, runtimeId);
        }
    }

    public static void writeBiomeStorage(ByteBuf output, ChunkView.Storage storage) {
        writeHeaderAndWords(output, storage);
        List<Integer> palette = storage.palette();
        if (storage.bitsPerEntry() != 0) BedrockBinary.writeVarInt(output, palette.size());
        for (int biomeId : palette) BedrockBinary.writeVarInt(output, biomeId);
    }

    private static void writeHeaderAndWords(ByteBuf output, ChunkView.Storage storage) {
        Objects.requireNonNull(output, "output");
        Objects.requireNonNull(storage, "storage");

        output.writeByte((storage.bitsPerEntry() << 1) | 1);
        for (int word : storage.words()) output.writeIntLE(word);
    }
}
