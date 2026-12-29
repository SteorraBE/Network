package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

public record ActorEventPacket(long runtimeId, int eventId, int data,
                               LevelSoundEventPacket.Position fireAt) implements BedrockPacket {
    public ActorEventPacket {
        if (eventId < 0 || eventId > 255) throw new IllegalArgumentException("Invalid actor event ID");
    }

    public ActorEventPacket(long runtimeId, Type type) {
        this(runtimeId, type, 0);
    }

    public ActorEventPacket(long runtimeId, Type type, int data) {
        this(runtimeId, type.id, data, null);
    }

    @Override public int packetId() { return BedrockProtocol.ACTOR_EVENT_PACKET; }

    public Type type() { return Type.BY_ID[eventId]; }

    public enum Type {
        UNKNOWN(-1), HURT(2), DEATH(3), IN_LOVE(26), DRINK_POTION(29), FEED(57), GROW_UP(76), DRINK_MILK(78);

        private static final Type[] BY_ID = new Type[256];
        static {
            java.util.Arrays.fill(BY_ID, UNKNOWN);
            for (Type type : values()) if (type.id >= 0) BY_ID[type.id] = type;
        }

        private final int id;

        Type(int id) { this.id = id; }
    }
}
