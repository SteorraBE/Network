package com.jaiden.steorra.core.network;

import com.jaiden.steorra.core.network.bedrock.auth.BedrockIdentity;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import static com.jaiden.steorra.core.network.NetworkPolicy.Decision.*;
import static org.junit.jupiter.api.Assertions.*;

class AdmissionQueueTest {
    private final NetworkPolicy policy = new NetworkPolicy(Map.of(
            "max-players", 2, "login-queue-size", 2, "queue-timeout-seconds", 1));

    private static BedrockIdentity account(int id) {
        return new BedrockIdentity("Player" + id, new UUID(0, id), Integer.toString(id), "", null, Map.of(), true);
    }

    @Test
    void positionsTrackCancellationsPromotionAndShutdown() {
        var first = policy.reserve(account(1), 0);
        policy.reserve(account(2), 0);
        var third = policy.reserve(account(3), 0);
        var fourth = policy.reserve(account(4), 0);
        assertEquals(2, fourth.position());
        assertEquals(new NetworkPolicy.QueueEntry(2, 0, 1), policy.queued("player4", 5).orElseThrow());
        third.release();
        assertEquals(1, fourth.position());
        first.release();
        assertEquals(ACCEPT, fourth.poll(10));
        assertEquals(0, fourth.position());
        assertTrue(policy.queued("Player4", 10).isEmpty());
        policy.drain();
        assertEquals(DENIED, policy.reserve(account(5), 11).decision());
    }

    @Test
    void trafficRatesUseCompletedSecondsAndExpireWhileIdle() {
        var traffic = new NetworkTraffic();
        traffic.receive(2048, 0);
        traffic.receive(512, 999_999_999L);
        traffic.send(1024, 10);
        assertEquals(new NetworkTraffic.Snapshot(2560, 1024, 2, 1, 2560, 1024),
                traffic.snapshot(1_000_000_000L));
        assertEquals(new NetworkTraffic.Snapshot(2560, 1024, 2, 1, 0, 0),
                traffic.snapshot(3_000_000_000L));
    }

    @Test
    void cancellationTimeoutAndReconnectCannotStealOrReleaseAnotherSlot() {
        var first = policy.reserve(account(1), 0);
        var second = policy.reserve(account(2), 0);
        var expired = policy.reserve(account(3), 0);
        var cancelled = policy.reserve(account(4), 1);
        assertEquals(ACCEPT, first.decision());
        assertEquals(ACCEPT, second.decision());
        assertEquals(WAIT, expired.decision());
        assertEquals(WAIT, cancelled.decision());
        assertEquals(FULL, policy.reserve(account(5), 2).decision());
        cancelled.release();
        var next = policy.reserve(account(5), 3);
        first.release();
        assertEquals(WAIT, next.poll(999_999_999L));
        assertEquals(ACCEPT, next.poll(1_000_000_000L));
        second.release();
        var reconnect = policy.reserve(account(3), 1_000_000_001L);
        assertEquals(ACCEPT, reconnect.decision());
        assertEquals(EXPIRED, expired.poll(1_000_000_002L));
        expired.release();
        cancelled.release();
        var duplicate = policy.reserve(account(3), 1_000_000_003L);
        assertEquals(DUPLICATE, duplicate.decision());
        duplicate.release();
        assertEquals(WAIT, policy.reserve(account(6), 1_000_000_004L).decision());
    }

    @Test
    void freshLoginPrunesExpiredQueueWithoutWaitingForMaintenance() {
        var active = policy.reserve(account(1), 0);
        policy.reserve(account(2), 0);
        var expired = policy.reserve(account(3), 0);
        var waiting = policy.reserve(account(4), 500_000_000L);
        active.release();
        var replacement = policy.reserve(account(3), 1_000_000_000L);
        assertEquals(EXPIRED, expired.decision());
        assertEquals(WAIT, replacement.poll(1_000_000_000L));
        assertEquals(ACCEPT, waiting.poll(1_000_000_000L));
        waiting.release();
        assertEquals(ACCEPT, replacement.poll(1_000_000_000L));
    }

    @Test
    void concurrentLoginsRespectBothLimitsAndReturnAllCapacity() throws Exception {
        var start = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var requests = IntStream.range(1, 21).mapToObj(i -> executor.submit(() -> {
                start.await();
                return policy.reserve(account(i), 0);
            })).toList();
            start.countDown();
            int accepted = 0;
            int waiting = 0;
            for (var request : requests) {
                switch (request.get().decision()) {
                    case ACCEPT -> accepted++;
                    case WAIT -> waiting++;
                    case FULL -> {}
                    default -> fail("Unexpected admission result");
                }
            }
            assertEquals(2, accepted);
            assertEquals(2, waiting);
            for (var request : requests) request.get().release();
        }
        assertEquals(ACCEPT, policy.reserve(account(1), 1).decision());
        assertEquals(ACCEPT, policy.reserve(account(2), 1).decision());
    }
}
