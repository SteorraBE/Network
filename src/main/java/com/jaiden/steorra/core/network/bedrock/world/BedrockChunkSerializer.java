package com.jaiden.steorra.core.network.bedrock.world;

import java.util.function.IntUnaryOperator;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

import java.util.Objects;

public final class BedrockChunkSerializer {
    private static final int SUBCHUNK_VERSION = 8;

    private BedrockChunkSerializer() {}

    public static SerializedChunk serialize(ChunkView chunk,
                                            IntUnaryOperator runtimeIds) {
        Objects.requireNonNull(chunk, "chunk");
        Objects.requireNonNull(runtimeIds, "runtimeIds");

        int subChunkCount = chunk.serializedSubChunkCount();
        if (subChunkCount < 0 || subChunkCount > chunk.sectionCount() || chunk.sectionCount() > 64)
            throw new IllegalArgumentException("Invalid Bedrock section count");
        ByteBuf output = Unpooled.buffer(Math.max(128, subChunkCount * 256));
        try {
            for (int index = 0; index < subChunkCount; index++) {
                writeSubChunk(output, chunk.subChunkByIndex(index), runtimeIds);
            }

            for (int index = 0; index < chunk.sectionCount(); index++) {
                BedrockPalettedStorageSerializer.writeBiomeStorage(output, chunk.subChunkByIndex(index).biomes());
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
                                      ChunkView.Section subChunk,
                                      IntUnaryOperator runtimeIds) {
        output.writeByte(SUBCHUNK_VERSION);
        output.writeByte(subChunk.blockLayerCount());
        for (int layer = 0; layer < subChunk.blockLayerCount(); layer++) {
            BedrockPalettedStorageSerializer.writeBlockStorage(
                    output, subChunk.blockLayer(layer), runtimeIds);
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
