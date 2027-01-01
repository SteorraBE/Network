package com.jaiden.steorra.core.network.bedrock;

import com.jaiden.steorra.core.network.NetworkPolicy;
import com.jaiden.steorra.core.network.NetworkTraffic;
import com.jaiden.steorra.core.network.bedrock.auth.BedrockAuthService;
import com.jaiden.steorra.core.network.bedrock.auth.BedrockIdentity;
import com.jaiden.steorra.core.network.bedrock.crypto.BedrockCrypto;
import com.jaiden.steorra.core.network.bedrock.crypto.BedrockEncryption;
import com.jaiden.steorra.core.network.bedrock.packet.*;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.security.KeyPair;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import javax.crypto.SecretKey;

/**
 * One session per transport connection. Override the protected callbacks to
 * implement a host. Callbacks and writes run on the owning event loop.
 */
public class ProtocolSession {
    public enum Stage { PACKS, QUEUED, ADMITTED, PLAYING, CLOSED }

    /** Called after identity verification and transport binding. */
    protected void authenticated(BedrockIdentity user) {}

    /** Host-supplied immutable pack, or null when no pack is advertised. */
    protected ResourcePack resourcePack() { return null; }

    /** Called on admission. A host may defer play while preparing its world. */
    protected void beginStartGame() {
        state = State.PLAY;
        publish(Stage.PLAYING, 0);
    }

    /** Return false to drop a packet before expensive decoding. */
    protected boolean acceptPacket(int id) { return true; }

    /** Receives decoded non-login packets. No pooled buffers escape decoding. */
    protected void onPacket(BedrockPacket packet) {}

    /** Called once when the transport closes, including failed logins. */
    protected void onClose() {}

    /** Periodic event-loop maintenance during play. */
    protected void onTick(long now) {}

    /** Queue position is zero outside QUEUED. */
    protected void publish(Stage stage, int position) {}

    public final int protocolVersion() { return BedrockProtocol.PROTOCOL_VERSION; }
    public final java.net.InetSocketAddress remoteAddress() { return transport.remoteAddress(); }
    public final String transportName() { return transport.transportName(); }
    public String connectionMetrics() { return transport.connectionMetrics(); }
    /** Schedule a write or host action from another thread. */
    public final void execute(Runnable action) {
        transport.execute(() -> {
            if (!disconnecting && !transport.isClosed()) action.run();
        });
    }

    /** Write on the session event loop with negotiated compression and encryption. */
    public final void send(BedrockPacket packet) { sendPacket(packet, compressionEnabled); }

    private static final int MAX_PACKET_SIZE = 8 * 1024 * 1024;
    private static final int MAX_PACKETS_PER_BATCH = 1024;
    protected static final BedrockAuthService AUTH_SERVICE = new BedrockAuthService();
    public enum State {
        AWAITING_NETWORK_SETTINGS,
        AWAITING_LOGIN,
        AUTHENTICATING,
        AWAITING_CLIENT_HANDSHAKE,
        RESOURCE_PACKS,
        QUEUED,
        PREPARING_START_GAME,
        AWAITING_START_GAME,
        PLAY
    }

    private final BedrockAuthService authentication;
    private final NetworkPolicy policy;
    private final NetworkPolicy.Bucket packets;
    private final NetworkPolicy.Bucket inboundBytes = new NetworkPolicy.Bucket(16 * 1024 * 1024, 2);
    private final NetworkPolicy.Bucket decodedBytes = new NetworkPolicy.Bucket(32 * 1024 * 1024, 2);
    private final NetworkPolicy.Bucket packRequests = new NetworkPolicy.Bucket(32, 1);
    private long joinStarted = System.nanoTime();
    private NetworkPolicy.Admission admission;
    private final NetworkTraffic traffic = new NetworkTraffic();
    private final CompletableFuture<Void> closed = new CompletableFuture<>();
    private boolean closing;
    private boolean packRequested;
    private int lastPosition;
    protected final BedrockTransport transport;
    protected State state = State.AWAITING_NETWORK_SETTINGS;
    protected boolean disconnecting;
    private boolean compressionEnabled;
    private BedrockEncryption encryption;
    protected BedrockIdentity identity;
    private boolean resourcePackStackSent;
    private boolean clientSupportsBlobCache;

    public ProtocolSession(BedrockTransport transport, NetworkPolicy policy) {
        this(transport, AUTH_SERVICE, policy);
    }

    protected ProtocolSession(BedrockTransport transport, BedrockAuthService authentication, NetworkPolicy policy) {
        this.policy = policy;
        this.packets = policy.packetBudget();
        this.authentication = authentication;
        this.transport = transport;
    }

    public final State state() {
        return state;
    }

    public final boolean clientSupportsBlobCache() {
        return clientSupportsBlobCache;
    }

    /** Null until credentials are verified. Use authenticated() for transport proof. */
    public final BedrockIdentity identity() {
        return identity;
    }

    /** Transport entry point. Rejected frames throw and must terminate this connection. */
    public final void handleBatch(byte[] batchPayload) {
        if (disconnecting || transport.isClosed()) return;
        long receivedAt = System.nanoTime();
        traffic.receive(batchPayload.length, receivedAt);
        policy.traffic.receive(batchPayload.length, receivedAt);
        if (batchPayload.length == 0 || batchPayload.length > MAX_PACKET_SIZE
                || !inboundBytes.take(batchPayload.length, System.nanoTime()))
            throw new IllegalArgumentException("Inbound batch limit");
        if (encryption != null) {
            policy.host().startSection("Decrypt");
            try {
                batchPayload = encryption.decrypt(batchPayload);
            } finally {
                policy.host().endSection("Decrypt");
            }
        }
        int offset = 0;
        if (compressionEnabled) {
            if (batchPayload.length == 0) throw new IllegalArgumentException("Missing compression header");
            switch (batchPayload[0] & 0xff) {
                case BedrockProtocol.COMPRESSION_HEADER_NONE -> offset = 1;
                case BedrockProtocol.COMPRESSION_HEADER_ZLIB -> {
                    policy.host().startSection("Decompress");
                    try {
                        batchPayload = BedrockCompression.decompressZlib(batchPayload, 1);
                    } finally {
                        policy.host().endSection("Decompress");
                    }
                }
                case BedrockProtocol.COMPRESSION_HEADER_SNAPPY ->
                        throw new IllegalArgumentException("Snappy received after zlib negotiation");
                default -> throw new IllegalArgumentException("Unknown Bedrock compression header");
            }
        }
        int length = batchPayload.length - offset;
        if (length == 0 || !decodedBytes.take(length, System.nanoTime()))
            throw new IllegalArgumentException("Decoded batch limit");
        policy.host().startSection("Batch");
        try {
            decodeBatch(batchPayload, offset);
        } finally {
            policy.host().endSection("Batch");
        }
    }

    private void decodeBatch(byte[] payload, int offset) {
        ByteBuf buffer = Unpooled.wrappedBuffer(payload, offset, payload.length - offset);
        try {
            int packetCount = 0;
            while (!disconnecting && !transport.isClosed() && buffer.isReadable()) {
                if (++packetCount > MAX_PACKETS_PER_BATCH) {
                    throw new IllegalArgumentException("Too many packets in one Bedrock batch");
                }

                int packetLength = BedrockBinary.readUnsignedVarInt(buffer);
                if (packetLength <= 0 || packetLength > MAX_PACKET_SIZE || packetLength > buffer.readableBytes()) {
                    throw new IllegalArgumentException("Invalid Bedrock packet length " + packetLength);
                }
                handleGamePacket(buffer.readSlice(packetLength));
            }
        } finally {
            buffer.release();
        }
    }

    protected int lastJoinPacket;
    private final short[] recentPackets = new short[128];
    private int packetIndex;
    private int sampleSize;

    private String packetLimitMessage(int rejected) {
        int[] counts = new int[BedrockProtocol.PACKET_ID_MASK + 1];
        for (int i = 0; i < sampleSize; i++) counts[recentPackets[i]]++;
        var message = new StringBuilder("Packet rate limit (rejected 0x")
                .append(Integer.toHexString(rejected)).append(", top IDs in last ").append(sampleSize);
        for (int rank = 0; rank < 4; rank++) {
            int top = 0;
            for (int i = 1; i < counts.length; i++) if (counts[i] > counts[top]) top = i;
            if (counts[top] == 0) break;
            message.append(", 0x").append(Integer.toHexString(top)).append('=').append(counts[top]);
            counts[top] = 0;
        }
        return message.append(')').toString();
    }

    private void handleGamePacket(ByteBuf packet) {
        int header = BedrockBinary.readUnsignedVarInt(packet);
        if ((header & ~0x3fff) != 0) throw new IllegalArgumentException("Invalid packet header");
        int packetId = header & BedrockProtocol.PACKET_ID_MASK;
        if (!packets.take(1, System.nanoTime())) throw new IllegalArgumentException(packetLimitMessage(packetId));
        recentPackets[packetIndex] = (short) packetId;
        packetIndex = (packetIndex + 1) % recentPackets.length;
        if (sampleSize < recentPackets.length) sampleSize++;
        if (state != State.PLAY) lastJoinPacket = packetId;
        int senderSubClient = (header >>> 10) & 0x03;
        int targetSubClient = (header >>> 12) & 0x03;

        String section = switch (packetId) {
            case BedrockProtocol.REQUEST_CHUNK_RADIUS_PACKET -> "RequestChunkRadius (0x45)";
            case BedrockProtocol.PLAYER_AUTH_INPUT_PACKET -> "PlayerAuthInput (0x90)";
            default -> "Packet 0x" + Integer.toHexString(packetId);
        };
        policy.host().startSection(section);
        try {
            dispatchGamePacket(packetId, senderSubClient, targetSubClient, packet);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("Malformed Bedrock game packet 0x"
                    + Integer.toHexString(packetId) + ": " + exception.getMessage(), exception);
        } finally {
            policy.host().endSection(section);
        }
    }

    private void dispatchGamePacket(int packetId, int senderSubClient, int targetSubClient, ByteBuf packet) {
        if (senderSubClient != 0 || targetSubClient != 0) {
            throw new IllegalArgumentException("Unsupported sub-client");
        }

        if (packetId == BedrockProtocol.CLIENT_TO_SERVER_HANDSHAKE_PACKET) {
            handleClientToServerHandshake(packet);
            return;
        }

        if (state == State.QUEUED) return;
        if (packetId == BedrockProtocol.LOGIN_PACKET && state != State.AWAITING_LOGIN)
            throw new IllegalArgumentException("Unexpected login");
        if (state != State.PLAY && (packetId == BedrockProtocol.SERVERBOUND_CURSOR_ITEM_DRAG_PACKET
                || packetId == BedrockProtocol.INVENTORY_TRANSACTION_PACKET
                || packetId == BedrockProtocol.PLAYER_AUTH_INPUT_PACKET))
            throw new IllegalArgumentException("Gameplay input before login");
        if ((state == State.AWAITING_NETWORK_SETTINGS || state == State.AWAITING_LOGIN
                || state == State.AUTHENTICATING || state == State.AWAITING_CLIENT_HANDSHAKE)
                && packetId != BedrockProtocol.REQUEST_NETWORK_SETTINGS_PACKET
                && packetId != BedrockProtocol.LOGIN_PACKET
                && packetId != BedrockProtocol.CLIENT_CACHE_STATUS_PACKET) return;
        if (!acceptPacket(packetId)) return;
        switch (packetId) {
            case BedrockProtocol.MOVE_PLAYER_PACKET, BedrockProtocol.UPDATE_BLOCK_PACKET,
                    BedrockProtocol.LEVEL_EVENT_PACKET, BedrockProtocol.SET_ACTOR_MOTION_PACKET,
                    BedrockProtocol.SET_ACTOR_LINK_PACKET, BedrockProtocol.SET_HEALTH_PACKET,
                    BedrockProtocol.SET_SPAWN_POSITION_PACKET, BedrockProtocol.CHANGE_DIMENSION_PACKET -> {
                return;
            }
        }
        if (packetId == BedrockProtocol.CLIENT_MOVEMENT_PREDICTION_SYNC_PACKET && state != State.PLAY) return;
        if (packetId == BedrockProtocol.ITEM_STACK_REQUEST_PACKET && state != State.PLAY) return;
        BedrockPacket decoded;
        try {
            decoded = BedrockPacketCodec.decode(packetId, packet);
        } catch (StackPackets.UnsupportedAction unsupported) {
            onPacket(new StackPackets.Requests(List.of(new StackPackets.Request(unsupported.id, List.of()))));
            return;
        }
        if (decoded instanceof RequestNetworkSettingsPacket request) {
            handleRequestNetworkSettings(request);
        } else if (decoded instanceof LoginPacket login) {
            handleLogin(login);
        } else if (decoded instanceof ClientCacheStatusPacket status) {
            clientSupportsBlobCache = status.supported();
        } else if (decoded instanceof ResourcePackClientResponsePacket response) {
            handleResourcePackClientResponse(response);
        } else if (decoded instanceof ResourcePackChunkRequestPacket request) {
            handleResourcePackChunkRequest(request);
        } else if (decoded != null) {
            onPacket(decoded);
        }
    }

    private void handleRequestNetworkSettings(RequestNetworkSettingsPacket packet) {
        if (state != State.AWAITING_NETWORK_SETTINGS) {
            throw new IllegalArgumentException("RequestNetworkSettings received in state " + state);
        }

        int clientProtocol = packet.protocolVersion();
        System.out.println("[Bedrock] RequestNetworkSettings protocol=" + clientProtocol);
        if (!acceptProtocol(clientProtocol)) return;
        if (!policy.attach(this)) {
            transport.close("Server stopping");
            return;
        }

        NetworkSettingsPacket settings = new NetworkSettingsPacket(
                BedrockProtocol.COMPRESSION_THRESHOLD,
                BedrockProtocol.COMPRESSION_ZLIB,
                false,
                0,
                0.0F
        );
        sendPacket(settings, false);
        compressionEnabled = true;
        state = State.AWAITING_LOGIN;
        System.out.println("[Bedrock] Negotiated Minecraft " + BedrockProtocol.MINECRAFT_VERSION +
                " / protocol " + BedrockProtocol.PROTOCOL_VERSION + " with zlib compression");
    }

    private boolean acceptProtocol(int protocol) {
        if (BedrockProtocol.supports(protocol)) return true;
        int status = protocol < BedrockProtocol.PROTOCOL_VERSION
                ? PlayStatusPacket.LOGIN_FAILED_CLIENT_OLD : PlayStatusPacket.LOGIN_FAILED_SERVER_OLD;
        sendPacket(new PlayStatusPacket(status), compressionEnabled);
        disconnecting = true;
        transport.execute(() -> transport.close("Unsupported Bedrock protocol " + protocol));
        return false;
    }

    private void handleLogin(LoginPacket packet) {
        if (state != State.AWAITING_LOGIN) {
            throw new IllegalArgumentException("Login received in state " + state);
        }

        System.out.println("[Bedrock] Login received: protocol=" + packet.protocolVersion() +
                ", authInfo=" + packet.authInfoJson().length() + " chars" +
                ", clientJwt=" + packet.clientDataJwt().length() + " chars");
        if (!acceptProtocol(packet.protocolVersion())) return;

        if (!policy.beginAuthentication()) {
            disconnect("Login service busy. Try again shortly.");
            return;
        }
        state = State.AUTHENTICATING;
        Thread.startVirtualThread(() -> authenticateOffThread(packet));
    }

    private void authenticateOffThread(LoginPacket packet) {
        policy.host().startSection("Authentication");
        try {
            BedrockIdentity authenticatedIdentity = authentication.authenticate(packet);
            if (transport.bindsLoginIdentity()) {
                transport.execute(() -> finishTransportAuthentication(authenticatedIdentity));
                return;
            }
            KeyPair serverKeyPair = BedrockCrypto.createServerKeyPair();
            byte[] salt = BedrockCrypto.createSalt();
            SecretKey secretKey = BedrockCrypto.deriveSecretKey(
                    serverKeyPair.getPrivate(),
                    authenticatedIdentity.identityPublicKey(),
                    salt
            );
            String handshakeJwt = BedrockCrypto.createHandshakeJwt(serverKeyPair, salt);

            transport.execute(() -> finishAuthentication(authenticatedIdentity, secretKey, handshakeJwt));
        } catch (Exception exception) {
            transport.execute(() -> failAuthentication(exception));
        } finally {
            policy.endAuthentication();
            policy.host().endSection("Authentication");
        }
    }

    private void finishAuthentication(BedrockIdentity authenticatedIdentity, SecretKey secretKey, String handshakeJwt) {
        if (disconnecting || transport.isClosed() || state != State.AUTHENTICATING) {
            return;
        }

        identity = authenticatedIdentity;
        sendPacket(new ServerToClientHandshakePacket(handshakeJwt), true);
        encryption = new BedrockEncryption(secretKey);
        state = State.AWAITING_CLIENT_HANDSHAKE;
        System.out.println("[Crypto] ServerToClientHandshake sent; AES-CTR enabled for subsequent Bedrock batches");
    }

    private void finishTransportAuthentication(BedrockIdentity authenticatedIdentity) {
        if (disconnecting || transport.isClosed() || state != State.AUTHENTICATING) return;
        try {
            transport.bindLoginIdentity(authenticatedIdentity.identityPublicKey());
        } catch (IllegalArgumentException exception) {
            failAuthentication(exception);
            return;
        }
        identity = authenticatedIdentity;
        beginResourcePacks();
    }

    private void failAuthentication(Exception exception) {
        if (transport.isClosed()) {
            return;
        }
        System.out.println("[Auth] Login rejected: " + exception.getClass().getSimpleName());
        transport.close("Bedrock authentication failed");
    }

    private void handleClientToServerHandshake(ByteBuf payload) {
        if (state != State.AWAITING_CLIENT_HANDSHAKE) {
            throw new IllegalArgumentException("ClientToServerHandshake received in state " + state);
        }
        if (payload.isReadable()) {
            throw new IllegalArgumentException("ClientToServerHandshake must have an empty payload");
        }
        if (encryption == null || identity == null) {
            throw new IllegalStateException("Client handshake arrived before Steorra enabled encryption");
        }

        beginResourcePacks();
    }

    private void beginResourcePacks() {
        String denial = policy.denial(identity);
        if (denial != null) {
            disconnect(denial);
            return;
        }
        authenticated(identity);
        if (disconnecting || transport.isClosed()) return;
        state = State.RESOURCE_PACKS;
        publish(Stage.PACKS, 0);
        sendPacket(new PlayStatusPacket(PlayStatusPacket.LOGIN_SUCCESS), true);
        var pack = resourcePack();
        sendPacket(pack == null ? ResourcePacksInfoPacket.empty()
                : new ResourcePacksInfoPacket(true, true, false, false, new java.util.UUID(0, 0), "",
                        List.of(new ResourcePacksInfoPacket.Entry(pack.id().toString(), pack.version(), pack.size()))), true);
        System.out.println("[Bedrock] Sent LoginSuccess + ResourcePacksInfo to " + identity.displayName());
    }

    private void handleResourcePackClientResponse(ResourcePackClientResponsePacket packet) {
        if (state != State.RESOURCE_PACKS) {
            throw new IllegalArgumentException("ResourcePackClientResponse received in state " + state);
        }

        System.out.println("[Bedrock] ResourcePackClientResponse status=" + packet.status() +
                " type=" + packet.responseType() + " packs=" + packet.packIds().size());
        switch (packet.status()) {
            case REFUSED -> {
                policy.refusedPack();
                disconnecting = true;
                transport.close("client refused resource packs");
            }
            case SEND_PACKS -> {
                if (resourcePackStackSent) throw new IllegalArgumentException("Pack request after stack");
                var pack = resourcePack();
                if (pack != null) {
                    sendPacket(pack.dataInfo(packet.packIds()), true);
                    if (!packRequested) policy.requestedPack();
                    packRequested = true;
                    return;
                }
                if (!packet.packIds().isEmpty())
                    throw new IllegalArgumentException("Client requested resource packs but Steorra advertised none");
                sendResourcePackStackOnce();
            }
            case HAVE_ALL_PACKS -> sendResourcePackStackOnce();
            case COMPLETED -> {
                if (!resourcePackStackSent) {
                    throw new IllegalArgumentException("Client completed resource packs before receiving ResourcePackStack");
                }
                policy.completedPacks();
                admission = policy.reserve(identity, System.nanoTime());
                policy.loginComplete(this);
                admit(admission.decision());
            }
        }
    }

    private void handleResourcePackChunkRequest(ResourcePackChunkRequestPacket request) {
        var pack = resourcePack();
        if (!packRequested || resourcePackStackSent || !packRequests.take(1, System.nanoTime())
                || state != State.RESOURCE_PACKS || pack == null
                || !pack.matches(request.packId())
                || request.chunk() < 0 || request.chunk() >= pack.chunkCount())
            throw new IllegalArgumentException("Invalid item resource pack chunk request");
        var bytes = pack.chunk(request.chunk());
        sendPacket(new ResourcePackChunkDataPacket(request.packId(), request.chunk(),
                (long) request.chunk() * pack.chunkSize(), bytes), true);
        policy.sentPackChunk(bytes.length);
    }

    public NetworkTraffic.Snapshot traffic() { return traffic.snapshot(System.nanoTime()); }

    public final void checkConnection() {
        if (disconnecting || transport.isClosed()) return;
        long now = System.nanoTime();
        if (state == State.PLAY) {
            onTick(now);
            return;
        }
        checkLogin();
    }

    public final void checkLogin() {
        if (state == State.PLAY || disconnecting || transport.isClosed()) return;
        long now = System.nanoTime();
        try {
            if (state == State.QUEUED) admit(admission.poll(now));
            else if (now - joinStarted >= 45_000_000_000L) transport.close("join timed out");
        } catch (RuntimeException failure) {
            transport.close("login failed");
        }
    }

    private void admit(NetworkPolicy.Decision result) {
        switch (result) {
            case WAIT -> {
                state = State.QUEUED;
                int position = admission.position();
                if (position != lastPosition && position > 0) {
                    lastPosition = position;
                    publish(Stage.QUEUED, position);
                }
            }
            case ACCEPT -> {
                String denial = policy.denial(identity);
                if (denial != null) {
                    disconnect(denial);
                    return;
                }
                joinStarted = System.nanoTime();
                publish(Stage.ADMITTED, 0);
                beginStartGame();
            }
            case FULL -> disconnect("Server and login queue are full.");
            case DUPLICATE -> disconnect("Already connected or queued.");
            case DENIED -> {
                disconnect(java.util.Objects.requireNonNullElse(policy.denial(identity), "Please reconnect."));
            }
            case EXPIRED -> {
                disconnect("Login queue expired. Please reconnect.");
            }
        }
    }

    public final CompletableFuture<Void> shutdown() {
        try {
            transport.execute(() -> {
                if (closing || transport.isClosed()) return;
                try {
                    if (!disconnecting && compressionEnabled)
                        sendPacket(new DisconnectPacket("Server stopping"), true);
                } finally {
                    disconnecting = true;
                    transport.close("Server stopping");
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            return CompletableFuture.completedFuture(null);
        }
        return closed;
    }

    /** Transport cleanup callback. To initiate closure, use kick or shutdown. */
    public final void close() {
        if (closing) return;
        closing = true;
        disconnecting = true;
        try {
            onClose();
        } finally {
            if (admission != null) {
                admission.release();
                admission = null;
            }
            policy.detach(this);
            closed.complete(null);
            publish(Stage.CLOSED, 0);
        }
    }

    public final void kick(String reason) {
        transport.execute(() -> {
            if (!disconnecting && !transport.isClosed()) disconnect(reason);
        });
    }

    protected final void disconnect(String message) {
        disconnecting = true;
        try {
            if (compressionEnabled) sendPacket(new DisconnectPacket(message), true);
        } finally {
            transport.execute(() -> transport.close(message));
        }
    }

    private void sendResourcePackStackOnce() {
        if (resourcePackStackSent) {
            return;
        }
        resourcePackStackSent = true;
        var pack = resourcePack();
        sendPacket(pack == null ? ResourcePackStackPacket.empty()
                : new ResourcePackStackPacket(true,
                        List.of(new ResourcePackStackPacket.Entry(pack.id().toString(), pack.version(), "")),
                        BedrockProtocol.MINECRAFT_VERSION, false, false), true);
        System.out.println("[Bedrock] Sent ResourcePackStack");
    }

    public final void sendPacket(BedrockPacket packet, boolean compressed) {
        if (closing || transport.isClosed()) return;
        if (compressed && !compressionEnabled) {
            throw new IllegalStateException("Cannot send a compressed Bedrock packet before NetworkSettings");
        }
        sendBatch(BedrockBatch.encode(packet, compressed));
    }

    protected final void sendBatch(byte[] transportBody) {
        if (encryption != null) {
            transportBody = encryption.encrypt(transportBody);
        }

        transport.sendBatch(transportBody);
        long now = System.nanoTime();
        traffic.send(transportBody.length, now);
        policy.traffic.send(transportBody.length, now);
    }

    public final boolean disconnecting() {
        return disconnecting;
    }

    public final boolean compressionEnabled() {
        return compressionEnabled;
    }

}
