package com.jaiden.steorra.core.network.raknet;

public enum RakNetReliability {
    UNRELIABLE(0, false, false, false),
    UNRELIABLE_SEQUENCED(1, false, true, false),
    RELIABLE(2, true, false, false),
    RELIABLE_ORDERED(3, true, false, true),
    RELIABLE_SEQUENCED(4, true, true, false),
    UNRELIABLE_WITH_ACK_RECEIPT(5, false, false, false),
    RELIABLE_WITH_ACK_RECEIPT(6, true, false, false),
    RELIABLE_ORDERED_WITH_ACK_RECEIPT(7, true, false, true);

    private final int id;
    private final boolean reliable;
    private final boolean sequenced;
    private final boolean ordered;

    RakNetReliability(int id, boolean reliable, boolean sequenced, boolean ordered) {
        this.id = id;
        this.reliable = reliable;
        this.sequenced = sequenced;
        this.ordered = ordered;
    }

    public int id() {
        return id;
    }

    public boolean reliable() {
        return reliable;
    }

    public boolean sequenced() {
        return sequenced;
    }

    public boolean ordered() {
        return ordered;
    }

    public boolean hasOrdering() {
        return sequenced || ordered;
    }

    public static RakNetReliability fromId(int id) {
        for (RakNetReliability value : values()) {
            if (value.id == id) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown RakNet reliability " + id);
    }
}
