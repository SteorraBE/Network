package com.jaiden.steorra.core.network.bedrock.world;

import java.util.List;

/** Read-only input to the Bedrock serializer. Keep stable until serialize returns. */
public interface ChunkView {
    int serializedSubChunkCount();
    int sectionCount();
    Section subChunkByIndex(int index);

    interface Section {
        int blockLayerCount();
        Storage blockLayer(int index);
        Storage biomes();
    }

    interface Storage {
        int bitsPerEntry();
        int[] words();
        List<Integer> palette();
    }
}
