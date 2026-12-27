package com.jaiden.steorra.core.network.bedrock.world;

import com.jaiden.steorra.api.block.BlockStateRegistry;
import com.jaiden.steorra.api.world.chunk.Chunk;
import com.jaiden.steorra.api.world.chunk.SubChunk;
import com.jaiden.steorra.core.network.bedrock.registry.BedrockBlockRuntimeRegistry;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

import java.util.Objects;

public final class BedrockChunkSerializer2169 {
    private static final int SUBCHUNK_VERSION = 8;

    private BedrockChunkSerializer2169() {}

    public static SerializedChunk serialize(Chunk chunk,
                                            BlockStateRegistry blockStates,
                                            BedrockBlockRuntimeRegistry runtimeIds) {
        Objects.requireNonNull(chunk, "chunk");
        Objects.requireNonNull(blockStates, "blockStates");
        Objects.requireNonNull(runtimeIds, "runtimeIds");

        int subChunkCount = chunk.serializedSubChunkCount();
        ByteBuf output = Unpooled.buffer(Math.max(128, subChunkCount * 256));
        try {
            for (int index = 0; index < subChunkCount; index++) {
                writeSubChunk(output, chunk.subChunkByIndex(index), blockStates, runtimeIds);
            }

            for (int index = 0; index < chunk.sectionCount(); index++) {
                BedrockPalettedStorageSerializer2169.writeBiomeStorage(output, chunk.subChunkByIndex(index).biomes());
            }

            output.writeByte(0);

            byte[] data = new byte[output.readableBytes()];
            output.getBytes(output.readerIndex(), data);
            return new SerializedChunk(subChunkCount, data);
        } finally {
            output.release();
        }
    }

    private static void writeSubChunk(ByteBuf output,
                                      SubChunk subChunk,
                                      BlockStateRegistry blockStates,
                                      BedrockBlockRuntimeRegistry runtimeIds) {
        output.writeByte(SUBCHUNK_VERSION);
        output.writeByte(subChunk.blockLayerCount());
        for (int layer = 0; layer < subChunk.blockLayerCount(); layer++) {
            BedrockPalettedStorageSerializer2169.writeBlockStorage(
                    output, subChunk.blockLayer(layer), blockStates, runtimeIds);
        }
    }

    public record SerializedChunk(int subChunkCount, byte[] data) {
        public SerializedChunk {
            if (subChunkCount < 0 || subChunkCount > 64) {
                throw new IllegalArgumentException("subChunkCount outside Bedrock range: " + subChunkCount);
            }
            Objects.requireNonNull(data, "data");
            data = data.clone();
        }

        @Override
        public byte[] data() {
            return data.clone();
        }

        public int dataLength() { return data.length; }
    }
}
