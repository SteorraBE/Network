package com.jaiden.steorra.core.network.nethernet;

import com.jaiden.steorra.core.network.NetherNetProvider;
import java.nio.file.Path;

/** Isolates Cloudburst signaling and native WebRTC from the default classpath. */
public final class CloudburstProvider implements NetherNetProvider {
    @Override public Prepared prepare(Path identityFile) throws Exception {
        var identity = new NetherNetServer.Prepared(identityFile);
        return (tcp, udp, address, world, online, policy) -> new NetherNetServer(
                identity, tcp, udp, address, policy.host().name(), world, policy.maxPlayers(), online, policy);
    }
}
