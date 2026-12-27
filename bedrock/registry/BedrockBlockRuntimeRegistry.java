package com.jaiden.steorra.core.network.bedrock.registry;

import com.jaiden.steorra.api.block.BlockState;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class BedrockBlockRuntimeRegistry {
    private final Map<Integer, BlockState> byRuntimeId;
    private final Map<BlockState, Integer> byState;

    public BedrockBlockRuntimeRegistry(List<BlockState> states) {
        Objects.requireNonNull(states, "states");
        Map<Integer, BlockState> byHash = new HashMap<>();
        Map<BlockState, Integer> reverse = new HashMap<>();
        for (BlockState state : states) {
            int runtimeId = BedrockBlockStateNbtCodec.networkHash(state);
            BlockState previous = byHash.putIfAbsent(runtimeId, state);
            if (previous != null) {
                throw new IllegalArgumentException("Duplicate Bedrock block network ID " + Integer.toUnsignedString(runtimeId)
                        + " for " + previous + " and " + state);
            }
            reverse.put(state, runtimeId);
        }
        this.byRuntimeId = Map.copyOf(byHash);
        this.byState = Map.copyOf(reverse);
    }

    public int size() { return byRuntimeId.size(); }

    public BlockState state(int runtimeId) {
        BlockState state = byRuntimeId.get(runtimeId);
        if (state == null) throw new IllegalArgumentException("Unknown Bedrock block network ID " + Integer.toUnsignedString(runtimeId));
        return state;
    }

    public int runtimeId(BlockState state) {
        Integer runtimeId = byState.get(state);
        if (runtimeId == null) throw new IllegalArgumentException("Block state is not present in this Bedrock runtime palette: " + state);
        return runtimeId;
    }

    public boolean contains(BlockState state) { return byState.containsKey(state); }
}
