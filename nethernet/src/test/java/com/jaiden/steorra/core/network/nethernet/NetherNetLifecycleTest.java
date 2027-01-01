package com.jaiden.steorra.core.network.nethernet;

import com.jaiden.steorra.core.network.NetworkPolicy;
import io.netty.channel.embedded.EmbeddedChannel;
import org.cloudburstmc.netty.channel.nethernet.AddressSource;
import org.cloudburstmc.netty.channel.nethernet.NetherNetClientChannel;
import org.cloudburstmc.netty.channel.nethernet.SourcedAddress;
import org.cloudburstmc.netty.channel.nethernet.signaling.NetherNetHTTPClientSignaling;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.InetSocketAddress;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class NetherNetLifecycleTest {
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void inactiveOrRemovedHandlerStopsMaintenance(boolean remove) {
        var signaling = new NetherNetHTTPClientSignaling();
        var client = new NetherNetClientChannel(signaling) {
            @Override public SourcedAddress reportedAddress() {
                return new SourcedAddress(new InetSocketAddress("127.0.0.1", 19132), AddressSource.SIGNALING, null);
            }
            @Override public boolean isActive() { return true; }
        };
        var policy = new NetworkPolicy(java.util.Map.of());
        var handler = new NetherNetSession(client, policy);
        var channel = new EmbeddedChannel(handler);
        try {
            assertEquals(1, policy.summary().connections());
            assertFalse(handler.isClosed());
            assertTrue(channel.runScheduledPendingTasks() >= 0);
            if (remove) channel.pipeline().remove(handler);
            else channel.pipeline().fireChannelInactive();
            channel.advanceTimeBy(2, TimeUnit.SECONDS);
            assertEquals(-1, channel.runScheduledPendingTasks());
            assertTrue(handler.isClosed());
            assertEquals(0, policy.summary().connections());
            assertFalse(handler.canSendChunks());
            assertFalse(handler.scheduleNanos(() -> fail("late work"), 0));
        } finally {
            channel.finishAndReleaseAll();
            signaling.close();
        }
    }
}
