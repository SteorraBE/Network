package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

import java.util.List;
import java.util.Objects;

public record LevelChunkPacket(int chunkX,
                               int chunkZ,
                               int dimension,
                               int subChunkCount,
                               Integer clientRequestSubChunkLimit,
                               boolean cacheEnabled,
                               List<Long> cacheBlobIds,
                               byte[] data) implements BedrockPacket {
    public LevelChunkPacket {
        if (subChunkCount < 0 || subChunkCount > 64) {
            throw new IllegalArgumentException("subChunkCount outside [0,64]: " + subChunkCount);
        }
        if (clientRequestSubChunkLimit != null
                && (clientRequestSubChunkLimit < -1 || clientRequestSubChunkLimit > 64)) {
            throw new IllegalArgumentException("clientRequestSubChunkLimit outside [-1,64]");
        }
        cacheBlobIds = List.copyOf(Objects.requireNonNull(cacheBlobIds, "cacheBlobIds"));
        if (cacheBlobIds.size() > 65) throw new IllegalArgumentException("Too many LevelChunk cache metadata entries");
        if (!cacheEnabled && !cacheBlobIds.isEmpty()) {
            throw new IllegalArgumentException("Cache metadata must be empty when LevelChunk caching is disabled");
        }
        Objects.requireNonNull(data, "data");
        data = data.clone();
    }

    public LevelChunkPacket(int chunkX, int chunkZ, int dimension, int subChunkCount, byte[] data) {
        this(chunkX, chunkZ, dimension, subChunkCount, null, false, List.of(), data);
    }

    @Override
    public byte[] data() {
        return data.clone();
    }

    @Override
    public int packetId() {
        return BedrockProtocol.LEVEL_CHUNK_PACKET;
    }
}
