package com.jaiden.steorra.core.network;

import com.jaiden.steorra.core.Server;
import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import com.jaiden.steorra.core.network.bedrock.BedrockSession;
import com.jaiden.steorra.core.network.bedrock.auth.BedrockIdentity;

import java.net.InetAddress;
import java.util.*;
import java.util.concurrent.Semaphore;

public final class NetworkPolicy {
    public enum Decision { ACCEPT, WAIT, FULL, DUPLICATE, DENIED, EXPIRED }
    private static final int ADDRESS_LIMIT = 8192;
    private final Map<InetAddress, Source> sources = new LinkedHashMap<>(128, 0.75f, true);
    private final Map<UUID, Admission> active = new HashMap<>();
    private final LinkedHashMap<UUID, Admission> waiting = new LinkedHashMap<>();
    private boolean positionsChanged;
    private final int capacity, queueSize, packets, packetBurstSeconds, datagrams, connections;
    private final long queueNanos;
    private final com.jaiden.steorra.core.admin.AccessRules access;
    public com.jaiden.steorra.core.admin.AccessRules access() { return access; }
    private final OfflineWindow[] offline = new OfflineWindow[1024];
    private final OfflineWindow offlineGlobal;
    private final Source overflow;
    private final Semaphore authentication = new Semaphore(32);
    private final Set<BedrockSession> sessions = new HashSet<>();
    private final Set<BedrockSession> pendingLogins = new HashSet<>();
    private static final int BUFFER_LIMIT = 64 * 1024 * 1024;
    private int buffered;
    private boolean draining;
    public final NetworkTraffic traffic = new NetworkTraffic();
    private long downloads, refusals, completedPacks, chunkBytes;

    public record Summary(int active, int capacity, int queued, int queueLimit, int connections,
                          boolean draining, long downloads, long refusals, long completedPacks, long chunkBytes) {}
    public record QueueEntry(int position, long waitedSeconds, long remainingSeconds) {}

    public synchronized Summary summary() {
        return new Summary(active.size(), capacity, waiting.size(), queueSize, sessions.size(),
                draining, downloads, refusals, completedPacks, chunkBytes);
    }

    public synchronized void requestedPack() { downloads++; }
    public synchronized void refusedPack() { refusals++; }
    public synchronized void completedPacks() { completedPacks++; }
    public synchronized void sentPackChunk(int length) { chunkBytes += length; }

    public synchronized boolean attach(BedrockSession session) {
        if (draining) return false;
        if (sessions.contains(session)) return true;
        if (sessions.size() >= 1024 || pendingLogins.size() >= 128) return false;
        pendingLogins.add(session);
        return sessions.add(session);
    }

    public synchronized void loginComplete(BedrockSession session) {
        pendingLogins.remove(session);
    }

    public synchronized void detach(BedrockSession session) {
        pendingLogins.remove(session);
        sessions.remove(session);
    }

    public synchronized void reserveIncoming(int bytes) {
        if (bytes < 0 || bytes > BUFFER_LIMIT - buffered)
            throw new IllegalArgumentException("Global RakNet incoming buffer limit");
        buffered += bytes;
    }

    public synchronized void releaseIncoming(int bytes) {
        if (bytes < 0 || bytes > buffered) throw new IllegalStateException("Invalid incoming buffer release");
        buffered -= bytes;
    }

    public void drain() {
        List<BedrockSession> pending;
        synchronized (this) {
            draining = true;
            pending = List.copyOf(sessions);
        }
        var closed = pending.stream().map(BedrockSession::shutdown)
                .toArray(java.util.concurrent.CompletableFuture<?>[]::new);
        java.util.concurrent.CompletableFuture.allOf(closed)
                .completeOnTimeout(null, 2, java.util.concurrent.TimeUnit.SECONDS).join();
    }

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
        if (!BedrockProtocol.supports(protocol))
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

    public final class Admission {
        private final UUID id;
        private final String name;
        private final long started;
        private volatile Decision decision;
        private int position;

        private Admission(BedrockIdentity user, long started, Decision decision) {
            this.id = user.identity();
            this.name = user.displayName();
            this.started = started;
            this.decision = decision;
        }

        public Decision decision() { return decision; }

        public int position() {
            synchronized (NetworkPolicy.this) {
                if (decision != Decision.WAIT) return 0;
                if (positionsChanged) {
                    int index = 0;
                    for (var ticket : waiting.values()) ticket.position = ++index;
                    positionsChanged = false;
                }
                return position;
            }
        }

        public Decision poll(long now) {
            synchronized (NetworkPolicy.this) {
                if (decision != Decision.WAIT) return decision;
                if (draining) return Decision.DENIED;
                expire(now);
                if (decision == Decision.WAIT && now - started >= queueNanos) {
                    waiting.remove(id, this);
                    positionsChanged = true;
                    decision = Decision.EXPIRED;
                }
                if (decision == Decision.WAIT && active.size() < capacity && waiting.firstEntry().getValue() == this) {
                    waiting.pollFirstEntry();
                    positionsChanged = true;
                    active.put(id, this);
                    decision = Decision.ACCEPT;
                }
                return decision;
            }
        }

        public void release() {
            synchronized (NetworkPolicy.this) {
                if (waiting.remove(id, this)) positionsChanged = true;
                else if (!active.remove(id, this)) return;
                decision = Decision.DENIED;
            }
        }
    }

    private void expire(long now) {
        while (!waiting.isEmpty() && now - waiting.firstEntry().getValue().started >= queueNanos) {
            waiting.pollFirstEntry().getValue().decision = Decision.EXPIRED;
            positionsChanged = true;
        }
    }

    public synchronized Admission reserve(BedrockIdentity user, long now) {
        var id = Objects.requireNonNull(user.identity());
        if (draining || !permits(user)) return new Admission(user, now, Decision.DENIED);
        expire(now);
        if (active.containsKey(id) || waiting.containsKey(id)) return new Admission(user, now, Decision.DUPLICATE);
        boolean ready = active.size() < capacity && waiting.isEmpty();
        if (!ready && waiting.size() >= queueSize) return new Admission(user, now, Decision.FULL);
        var ticket = new Admission(user, now, ready ? Decision.ACCEPT : Decision.WAIT);
        (ready ? active : waiting).put(id, ticket);
        if (!ready) ticket.position = waiting.size();
        return ticket;
    }

    public synchronized Optional<QueueEntry> queued(String name, long now) {
        expire(now);
        int position = 0;
        for (var ticket : waiting.values()) {
            position++;
            if (ticket.name.equalsIgnoreCase(name)) {
                long elapsed = Math.max(0, now - ticket.started);
                return Optional.of(new QueueEntry(position, elapsed / 1_000_000_000L,
                        Math.ceilDiv(queueNanos - elapsed, 1_000_000_000L)));
            }
        }
        return Optional.empty();
    }

    public Decision enter(BedrockIdentity user, long now) {
        return reserve(user, now).decision();
    }

    public synchronized Decision poll(UUID id, long now) {
        var ticket = waiting.get(id);
        return ticket == null ? Decision.DENIED : ticket.poll(now);
    }

    public synchronized void leave(UUID id) {
        var ticket = active.get(id);
        if (ticket == null) ticket = waiting.get(id);
        if (ticket != null) ticket.release();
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
