package com.jaiden.steorra.core.network.nethernet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import org.cloudburstmc.netty.channel.nethernet.signaling.HttpSignalingSettings;
import org.cloudburstmc.netty.channel.nethernet.signaling.NetherNetHTTPClientSignaling;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class NetherNetDiscoveryTest {
    @Test
    @EnabledIfSystemProperty(named = "steorra.soak", matches = "true")
    void loopbackDiscoveryReportsCurrentPopulationAndReleasesPort(@TempDir Path work) throws Exception {
        var provider = java.util.ServiceLoader.load(com.jaiden.steorra.core.network.NetherNetProvider.class)
                .findFirst().orElseThrow();
        var policy = new com.jaiden.steorra.core.network.NetworkPolicy(java.util.Map.of("max-players", 12));
        int tcp;
        int udp;
        try (var signaling = new ServerSocket(0); var rtc = new DatagramSocket(0)) {
            tcp = signaling.getLocalPort();
            udp = rtc.getLocalPort();
        }
        var endpoint = new InetSocketAddress("127.0.0.1", tcp);
        var online = new AtomicInteger();
        for (int restart = 0; restart < 2; restart++) {
            try (var server = provider.prepare(work.resolve("identity.pem"))
                    .bind(tcp, udp, "127.0.0.1", "flat", online::get, policy)) {
                assertNotNull(server);
                for (int count : new int[]{0, 2, 0}) {
                    online.set(count);
                    var pong = NetherNetHTTPClientSignaling.probe(endpoint, HttpSignalingSettings.DEFAULT)
                            .get(10, TimeUnit.SECONDS).motd();
                    assertEquals(policy.host().name(), pong.serverName());
                    assertEquals("flat", pong.levelName());
                    assertEquals(BedrockProtocol.PROTOCOL_VERSION, pong.protocol());
                    assertEquals(BedrockProtocol.MINECRAFT_VERSION, pong.version());
                    assertEquals(count, pong.playerCount());
                    assertEquals(12, pong.maxPlayerCount());
                }
            }
        }
    }
}
