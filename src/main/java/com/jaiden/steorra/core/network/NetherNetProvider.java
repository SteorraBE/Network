package com.jaiden.steorra.core.network;

import java.nio.file.Path;
import java.util.function.IntSupplier;

/** Optional service for hosts that enable NetherNet. Prepare and bind off the event loop. */
public interface NetherNetProvider {
    Prepared prepare(Path identityFile) throws Exception;

    interface Prepared {
        Listener bind(int signalingPort, int webRtcPort, String advertisedAddress,
                      String worldName, IntSupplier online, NetworkPolicy policy) throws Exception;
    }

    interface Listener extends AutoCloseable {
        @Override void close();
    }
}
