package com.jaiden.steorra.core.network.raknet;

public record RakNetFrame(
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
) {
    public RakNetFrame {
        payload = payload.clone();
    }

    @Override
    public byte[] payload() {
        return payload.clone();
    }
}
