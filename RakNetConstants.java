package com.jaiden.steorra.core.network;

public final class RakNetConstants {
    private RakNetConstants() {}

    private static final byte[] MAGIC = new byte[] {
        (byte) 0x00, (byte) 0xFF, (byte) 0xFF, (byte) 0x00,
        (byte) 0xFE, (byte) 0xFE, (byte) 0xFE, (byte) 0xFE,
        (byte) 0xFD, (byte) 0xFD, (byte) 0xFD, (byte) 0xFD,
        (byte) 0x12, (byte) 0x34, (byte) 0x56, (byte) 0x78
    };

    public static final int RAKNET_PROTOCOL_VERSION = 11;
    public static final int MIN_MTU = 576;
    public static final int MAX_MTU = 1492;
    public static final int IPV4_UDP_HEADER_SIZE = 28;
    public static final int SESSION_TIMEOUT_MILLIS = 30_000;
    public static final int HANDSHAKE_TIMEOUT_MILLIS = 10_000;
    public static final int RETRANSMIT_TIMEOUT_MILLIS = 500;
    public static final int MAX_RETRANSMIT_ATTEMPTS = 12;

    public static byte[] magic() {
        return MAGIC.clone();
    }

    public static int magicLength() {
        return MAGIC.length;
    }
}
