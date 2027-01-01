package com.jaiden.steorra.core.network.raknet;

/** Internal frame owns the payload array until delivery or queue eviction. */
record RakNetFrame(
        RakNetReliability reliability,
        int reliableIndex,
        int sequenceIndex,
        int orderIndex,
        int orderChannel,
        boolean split,
        int splitCount,
        int splitId,
        int splitIndex,
        byte[] payload
) {}
