package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import com.jaiden.steorra.core.player.PlayerCollision;

public record PlayerActorDataPacket(long runtimeEntityId, boolean breathing, short air, boolean spectator,
                                    boolean sprinting, boolean crouching, boolean swimming, float height, long tick,
                                    boolean showName, boolean usingItem, boolean burning, boolean hideArmor)
        implements BedrockPacket {
    public static final short MAX_AIR = 300;
    static final float WIDTH = PlayerCollision.WIDTH;
    private static final long ON_FIRE = 1L;
    private static final long CROUCHING = 1L << 1;
    private static final long SPRINTING = 1L << 3;
    private static final long USING_ITEM = 1L << 4;
    private static final long CAN_SHOW_NAME = 1L << 14;
    private static final long BREATHING = 1L << 35;
    private static final long HAS_COLLISION = 1L << 48;
    private static final long HAS_GRAVITY = 1L << 49;
    private static final long SWIMMING = 1L << 57;

    public PlayerActorDataPacket(long runtimeEntityId, boolean breathing, boolean spectator, long tick) {
        this(runtimeEntityId, breathing, MAX_AIR, spectator, false, false, false,
                PlayerCollision.STANDING_HEIGHT, tick);
    }

    public PlayerActorDataPacket(long runtimeEntityId, boolean breathing, short air, boolean spectator,
                                 boolean sprinting, boolean crouching, boolean swimming, float height, long tick) {
        this(runtimeEntityId, breathing, air, spectator, sprinting, crouching, swimming, height, tick, false);
    }

    public PlayerActorDataPacket(long runtimeEntityId, boolean breathing, short air, boolean spectator,
                                 boolean sprinting, boolean crouching, boolean swimming, float height, long tick, boolean showName) {
        this(runtimeEntityId, breathing, air, spectator, sprinting, crouching, swimming, height, tick, showName,
                false, false);
    }

    public PlayerActorDataPacket(long runtimeEntityId, boolean breathing, short air, boolean spectator,
                                 boolean sprinting, boolean crouching, boolean swimming, float height, long tick,
                                 boolean showName, boolean usingItem, boolean burning) {
        this(runtimeEntityId, breathing, air, spectator, sprinting, crouching, swimming, height, tick, showName,
                usingItem, burning, false);
    }

    long flags() {
        long flags = breathing ? BREATHING : 0L;
        if (burning) flags |= ON_FIRE;
        if (sprinting) flags |= SPRINTING;
        if (usingItem) flags |= USING_ITEM;
        if (showName) flags |= CAN_SHOW_NAME;
        if (crouching) flags |= CROUCHING;
        if (swimming) flags |= SWIMMING;
        return spectator ? flags : flags | HAS_COLLISION | HAS_GRAVITY;
    }

    @Override
    public int packetId() {
        return BedrockProtocol.SET_ACTOR_DATA_PACKET;
    }
}
