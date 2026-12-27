package com.jaiden.steorra.core.network.bedrock;

import java.util.Arrays;

public final class BedrockVoidWorld {
    private static final int OVERWORLD_BIOME_SUBCHUNKS = 24;
    private static final byte[] EMPTY_CHUNK_DATA = createEmptyChunkData();

    private BedrockVoidWorld() {}

    public static byte[] emptyChunkData() {
        return EMPTY_CHUNK_DATA.clone();
    }

    private static byte[] createEmptyChunkData() {
        byte[] data = new byte[2 + (OVERWORLD_BIOME_SUBCHUNKS - 1) + 1];
        data[0] = 0x01;
        data[1] = 0x00;
        Arrays.fill(data, 2, data.length - 1, (byte) 0xFF);
        data[data.length - 1] = 0x00;
        return data;
    }
}
