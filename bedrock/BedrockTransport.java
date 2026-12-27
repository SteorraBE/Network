package com.jaiden.steorra.core.network.bedrock;

import java.net.InetSocketAddress;
import java.security.PublicKey;

public interface BedrockTransport {
    InetSocketAddress remoteAddress();

    void execute(Runnable task);

    boolean isClosed();

    void close(String reason);

    void sendBatch(byte[] batch);

    default boolean canSendChunks() { return true; }

    default boolean bindsLoginIdentity() { return false; }

    default void bindLoginIdentity(PublicKey key) {
        throw new IllegalStateException("This transport does not provide a login identity binding");
    }
}
