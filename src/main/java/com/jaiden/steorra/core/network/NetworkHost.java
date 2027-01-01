package com.jaiden.steorra.core.network;

import com.jaiden.steorra.core.network.bedrock.BedrockTransport;
import com.jaiden.steorra.core.network.bedrock.ProtocolSession;
import com.jaiden.steorra.core.network.bedrock.auth.BedrockIdentity;

/** Per-server integration. Implementations must be thread-safe and nonblocking. */
@FunctionalInterface
public interface NetworkHost {
    /** Create a fresh session for each accepted transport. */
    ProtocolSession open(BedrockTransport transport, NetworkPolicy policy);

    /** Return a rejection message or null. Authentication is enforced separately. */
    default String denial(BedrockIdentity identity) { return null; }
    default String name() { return "Steorra"; }
    default int online(int connected) { return connected; }
    default void startSection(String name) {}
    default void endSection(String name) {}

    default void time(String name, Runnable task) {
        startSection(name);
        try {
            task.run();
        } finally {
            endSection(name);
        }
    }
}
