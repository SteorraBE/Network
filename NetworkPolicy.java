package com.jaiden.steorra.core.network;

import com.jaiden.steorra.core.Server;
import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import com.jaiden.steorra.core.network.bedrock.auth.BedrockIdentity;

import java.net.InetAddress;
import java.util.*;
import java.util.concurrent.Semaphore;

public final class NetworkPolicy {
    public enum Decision { ACCEPT, WAIT, FULL, DUPLICATE, DENIED, EXPIRED }
    private static final int ADDRESS_LIMIT = 8192;
    private final Map<InetAddress, Source> sources = new LinkedHashMap<>(128, 0.75f, true);
    private final Set<UUID> active = new HashSet<>();
    private final LinkedHashMap<UUID, Long> waiting = new LinkedHashMap<>();
    private final int capacity, queueSize, packets, packetBurstSeconds, datagrams, connections;
    private final long queueNanos;
    private final com.jaiden.steorra.core.admin.AccessRules access;
    public com.jaiden.steorra.core.admin.AccessRules access() { return access; }
    private final OfflineWindow[] offline = new OfflineWindow[1024];
    private final OfflineWindow offlineGlobal;
    private final Source overflow;
    private final Semaphore authentication = new Semaphore(32);

    public NetworkPolicy(Map<?, ?> config) {
        capacity = number(config, "max-players", 100, 1, 10000);
        queueSize = number(config, "login-queue-size", 32, 0, 1024);
        queueNanos = number(config, "queue-timeout-seconds", 15, 1, 120) * 1_000_000_000L;
        packets = number(config, "packets-per-second", 300, 30, 10000);
        packetBurstSeconds = number(config, "packet-burst-seconds", 1, 1, 3);
        datagrams = number(config, "datagrams-per-ip-second", 2000, 100, 100000);
        connections = number(config, "connections-per-ip-minute", 30, 1, 10000);
        int perBucket = number(config, "offline-packets-per-bucket-second", 32, 1, 256);
        offlineGlobal = new OfflineWindow(number(config, "offline-packets-global-second", 512, 1, 100000));
        Arrays.setAll(offline, ignored -> new OfflineWindow(perBucket));
        overflow = new Source(datagrams, connections);
        int protocol = number(config, "protocol", BedrockProtocol.PROTOCOL_VERSION, 1, Integer.MAX_VALUE);
        if (protocol != BedrockProtocol.PROTOCOL_VERSION)
            throw new IllegalArgumentException("Installed Bedrock codec requires protocol " + BedrockProtocol.PROTOCOL_VERSION);
        Object enabled = config.get("whitelist-enabled");
        if (config.containsKey("whitelist-enabled") && !(enabled instanceof Boolean))
            throw new IllegalArgumentException("whitelist-enabled must be true or false");
        Set<String> allowed = new HashSet<>();
        if (config.containsKey("whitelist")) {
            if (!(config.get("whitelist") instanceof List<?> entries))
                throw new IllegalArgumentException("whitelist must be a list of names or xuid: identifiers");
            for (Object entry : entries) {
                if (!(entry instanceof String s) || s.isBlank())
                    throw new IllegalArgumentException("Invalid whitelist entry");
                allowed.add(s.strip().toLowerCase(Locale.ROOT));
            }
        }
        access = new com.jaiden.steorra.core.admin.AccessRules(Boolean.TRUE.equals(enabled), allowed);
    }

    private static int number(Map<?, ?> config, String key, int fallback, int min, int max) {
        if (!config.containsKey(key)) return fallback;
        if (config.get(key) instanceof Integer n && n >= min && n <= max) return n;
        throw new IllegalArgumentException(key + " must be an integer between " + min + " and " + max);
    }

    public static NetworkPolicy current() {
        var server = Server.getInstance();
        return server == null ? new NetworkPolicy(Map.of()) : server.networkPolicy();
    }

    public int maxPlayers() { return capacity; }
    public boolean beginAuthentication() { return authentication.tryAcquire(); }
    public void endAuthentication() { authentication.release(); }
    public Bucket packetBudget() { return new Bucket(packets * packetBurstSeconds, packetBurstSeconds); }

    public boolean permits(BedrockIdentity user) {
        return access.denial(user) == null;
    }

    public synchronized Decision enter(BedrockIdentity user, long now) {
        if (!permits(user)) return Decision.DENIED;
        var id = Objects.requireNonNull(user.identity());
        if (active.contains(id) || waiting.containsKey(id)) return Decision.DUPLICATE;
        if (active.size() < capacity && waiting.isEmpty()) {
            active.add(id);
            return Decision.ACCEPT;
        }
        if (waiting.size() >= queueSize) return Decision.FULL;
        waiting.put(id, now);
        return Decision.WAIT;
    }

    public synchronized Decision poll(UUID id, long now) {
        Long start = waiting.get(id);
        if (start == null) return Decision.DENIED;
        if (now - start >= queueNanos) {
            waiting.remove(id);
            return Decision.EXPIRED;
        }
        if (active.size() == capacity || !waiting.firstEntry().getKey().equals(id)) return Decision.WAIT;
        waiting.remove(id);
        active.add(id);
        return Decision.ACCEPT;
    }

    public synchronized void leave(UUID id) {
        waiting.remove(id);
        active.remove(id);
    }

    synchronized boolean allowOffline(InetAddress address, long now) {
        if (address == null || !offlineGlobal.available(now)) return false;
        OfflineWindow bucket = offline[Math.floorMod(address.hashCode(), offline.length)];
        if (!bucket.available(now)) return false;
        bucket.record(now);
        offlineGlobal.record(now);
        return true;
    }

    private static final class OfflineWindow {
        private final long[] timestamps;
        private int next;
        private boolean full;

        OfflineWindow(int limit) {
            timestamps = new long[limit];
        }

        boolean available(long now) {
            return !full || now - timestamps[next] >= 1_000_000_000L;
        }

        void record(long now) {
            timestamps[next++] = now;
            if (next == timestamps.length) {
                next = 0;
                full = true;
            }
        }
    }

    public synchronized boolean allow(InetAddress address, boolean datagram, boolean connecting, long now) {
        if (address == null) return false;
        Source src = sources.get(address);
        if (src == null) {
            if (sources.size() >= ADDRESS_LIMIT) {
                var it = sources.values().iterator();
                if (now - it.next().last < 60_000_000_000L) src = overflow;
                else it.remove();
            }
            if (src == null) {
                src = new Source(datagrams, connections);
                sources.put(address, src);
            }
        }
        src.last = now;
        return (!datagram || src.traffic.take(1, now)) && (!connecting || src.opens.take(1, now));
    }

    private static final class Source {
        final Bucket traffic, opens;
        long last;
        Source(int datagrams, int connections) {
            traffic = new Bucket(datagrams, 1);
            opens = new Bucket(connections, 60);
        }
    }

    public static final class Bucket {
        private final double capacity, refill;
        private double remaining;
        private long previous;

        public Bucket(int limit, int seconds) {
            capacity = remaining = limit;
            refill = limit / (seconds * 1_000_000_000.0);
        }

        public boolean take(int cost, long now) {
            remaining = Math.min(capacity, remaining + Math.max(0, now - previous) * refill);
            previous = now;
            if (cost > remaining) return false;
            remaining -= cost;
            return true;
        }
    }
}
