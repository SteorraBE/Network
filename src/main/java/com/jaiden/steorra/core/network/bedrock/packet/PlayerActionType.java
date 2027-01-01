package com.jaiden.steorra.core.network.bedrock.packet;

public enum PlayerActionType {
    UNKNOWN(-1),
    START_DESTROY_BLOCK(0),
    ABORT_DESTROY_BLOCK(1),
    STOP_DESTROY_BLOCK(2),
    START_SLEEPING(5),
    STOP_SLEEPING(6),
    RESPAWN(7),
    START_JUMP(8),
    START_SPRINTING(9),
    STOP_SPRINTING(10),
    START_SNEAKING(11),
    STOP_SNEAKING(12),
    CREATIVE_DESTROY_BLOCK(13),
    CHANGE_DIMENSION_ACK(14),
    START_GLIDING(15),
    STOP_GLIDING(16),
    DENY_DESTROY_BLOCK(17),
    CRACK_BLOCK(18),
    LEGACY_SET_ENCHANTMENT_SEED(20),
    START_SWIMMING(21),
    STOP_SWIMMING(22),
    START_SPIN_ATTACK(23),
    STOP_SPIN_ATTACK(24),
    PREDICT_DESTROY_BLOCK(26),
    CONTINUE_DESTROY_BLOCK(27),
    START_ITEM_USE_ON(28),
    STOP_ITEM_USE_ON(29),
    HANDLED_TELEPORT(30),
    MISSED_SWING(31),
    START_CRAWLING(32),
    STOP_CRAWLING(33),
    START_FLYING(34),
    STOP_FLYING(35),
    START_USING_ITEM(37),
    SWAP_OFFHAND(38),
    COUNT(39);

    private static final PlayerActionType[] BY_WIRE_VALUE = new PlayerActionType[COUNT.wireValue + 2];

    static {
        for (PlayerActionType action : values()) BY_WIRE_VALUE[action.wireValue + 1] = action;
    }

    private final int wireValue;

    PlayerActionType(int wireValue) {
        this.wireValue = wireValue;
    }

    public int wireValue() {
        return wireValue;
    }

    public static PlayerActionType fromWireValue(int value) {
        if (value < -1 || value >= BY_WIRE_VALUE.length - 1 || BY_WIRE_VALUE[value + 1] == null) {
            throw new IllegalArgumentException("Unknown PlayerActionType " + value);
        }
        return BY_WIRE_VALUE[value + 1];
    }
}
