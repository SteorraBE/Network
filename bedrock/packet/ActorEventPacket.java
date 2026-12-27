package com.jaiden.steorra.core.network.bedrock.packet;

public record ActorEventPacket(long runtimeId, Type type) implements BedrockPacket {
    @Override public int packetId() { return 0x1B; }

    public enum Type {
        HURT(2), DEATH(3), IN_LOVE(26), GROW_UP(76);

        private final int id;

        Type(int id) { this.id = id; }

        int id() { return id; }
    }
}
