package com.jaiden.steorra.core.network.bedrock;

import java.net.InetSocketAddress;
import java.security.PublicKey;

/** Ordered, connection-scoped transport. Implementations serialize work on a single event loop. */
public interface BedrockTransport {
    InetSocketAddress remoteAddress();

    void execute(Runnable task);

    default boolean scheduleNanos(Runnable task, long delay) { return false; }

    default void executePromptly(Runnable task) { execute(task); }

    default String connectionMetrics() { return ""; }

    default String transportName() { return "Bedrock"; }

    boolean isClosed();

    void close(String reason);

    void sendBatch(byte[] batch);

    default boolean canSendChunks() { return true; }

    default int chunkStreamByteBudget() { return Integer.MAX_VALUE; }

    default boolean bindsLoginIdentity() { return false; }

    default void bindLoginIdentity(PublicKey key) {
        throw new IllegalStateException("This transport does not provide a login identity binding");
    }
}
