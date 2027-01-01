package com.jaiden.steorra.core.network.bedrock;

import com.jaiden.steorra.api.command.CommandManager;
import com.jaiden.steorra.api.command.CommandSender;
import com.jaiden.steorra.api.event.EventBus;
import com.jaiden.steorra.api.event.PlayerChatEvent;
import com.jaiden.steorra.api.event.PlayerCommandEvent;
import com.jaiden.steorra.api.event.PlayerGameModeChangeEvent;
import com.jaiden.steorra.api.event.PlayerJoinEvent;
import com.jaiden.steorra.api.event.PlayerLocation;
import com.jaiden.steorra.api.event.PlayerLoginEvent;
import com.jaiden.steorra.api.event.PlayerQuitEvent;
import com.jaiden.steorra.api.event.PlayerRespawnEvent;
import com.jaiden.steorra.api.event.PlayerTeleportEvent;
import com.jaiden.steorra.api.plugin.PluginScreen;
import com.jaiden.steorra.api.plugin.Sidebar;
import com.jaiden.steorra.api.scheduler.SyncTask;
import com.jaiden.steorra.api.world.BlockBreakProgress;
import com.jaiden.steorra.api.world.BlockBreakProgressListener;
import com.jaiden.steorra.api.world.BlockChange;
import com.jaiden.steorra.api.world.BlockChangeListener;
import com.jaiden.steorra.api.world.BlockPosition;
import com.jaiden.steorra.api.world.ChunkPos;
import com.jaiden.steorra.api.world.World;
import com.jaiden.steorra.core.Server;
import com.jaiden.steorra.core.TimingsProfiler;
import com.jaiden.steorra.core.gameplay.Bucket;
import com.jaiden.steorra.core.gameplay.BuildingStorage;
import com.jaiden.steorra.core.gameplay.MobManager;
import com.jaiden.steorra.core.gameplay.SplashPotion;
import com.jaiden.steorra.core.network.NetworkPolicy;
import com.jaiden.steorra.core.network.NetworkTraffic;
import com.jaiden.steorra.core.network.bedrock.BedrockSessionEvent.Stage;
import com.jaiden.steorra.core.network.bedrock.BedrockPlayerMovement.Posture;
import com.jaiden.steorra.core.network.bedrock.auth.BedrockAuthService;
import com.jaiden.steorra.core.network.bedrock.auth.BedrockIdentity;
import com.jaiden.steorra.core.network.bedrock.crypto.BedrockCrypto;
import com.jaiden.steorra.core.network.bedrock.crypto.BedrockEncryption;
import com.jaiden.steorra.core.network.bedrock.packet.ActorEventPacket;
import com.jaiden.steorra.core.network.bedrock.packet.ClientRequests;
import com.jaiden.steorra.core.network.bedrock.packet.PlayerSkinPacket;
import com.jaiden.steorra.core.network.bedrock.packet.LevelSoundEventPacket;
import com.jaiden.steorra.core.network.bedrock.packet.StackPackets;
import com.jaiden.steorra.core.network.bedrock.packet.AnimatePacket;
import com.jaiden.steorra.core.network.bedrock.packet.AvailableActorIdentifiersPacket;
import com.jaiden.steorra.core.network.bedrock.packet.BedrockCommands;
import com.jaiden.steorra.core.network.bedrock.packet.BedrockForms;
import com.jaiden.steorra.core.network.bedrock.packet.BedrockInventory;
import com.jaiden.steorra.core.network.bedrock.packet.BedrockPacket;
import com.jaiden.steorra.core.network.bedrock.packet.BedrockPacketCodec;
import com.jaiden.steorra.core.network.bedrock.packet.BiomeDefinitionListPacket;
import com.jaiden.steorra.core.network.bedrock.packet.ClientCacheStatusPacket;
import com.jaiden.steorra.core.network.bedrock.packet.DisconnectPacket;
import com.jaiden.steorra.core.network.bedrock.packet.BlockPickRequestPacket;
import com.jaiden.steorra.core.network.bedrock.packet.RequestAbilityPacket;
import com.jaiden.steorra.core.network.bedrock.packet.NetworkStackLatencyPacket;
import com.jaiden.steorra.core.network.bedrock.packet.EmotePacket;
import com.jaiden.steorra.core.network.bedrock.packet.EmoteListPacket;
import com.jaiden.steorra.core.network.bedrock.packet.InteractPacket;
import com.jaiden.steorra.core.network.bedrock.packet.JigsawStructureDataPacket;
import com.jaiden.steorra.core.network.bedrock.packet.LoginPacket;
import com.jaiden.steorra.core.network.bedrock.packet.NetworkSettingsPacket;
import com.jaiden.steorra.core.network.bedrock.packet.PacketViolationWarningPacket;
import com.jaiden.steorra.core.network.bedrock.packet.PlayStatusPacket;
import com.jaiden.steorra.core.network.bedrock.packet.PlayerActionPacket;
import com.jaiden.steorra.core.network.bedrock.packet.ClientMovementPredictionSyncPacket;
import com.jaiden.steorra.core.network.bedrock.packet.PlayerAuthInputPacket;
import com.jaiden.steorra.core.network.bedrock.packet.RequestChunkRadiusPacket;
import com.jaiden.steorra.core.network.bedrock.packet.RequestNetworkSettingsPacket;
import com.jaiden.steorra.core.network.bedrock.packet.ResourcePackChunkDataPacket;
import com.jaiden.steorra.core.network.bedrock.packet.ResourcePackChunkRequestPacket;
import com.jaiden.steorra.core.network.bedrock.packet.ResourcePackClientResponsePacket;
import com.jaiden.steorra.core.network.bedrock.packet.ResourcePackStackPacket;
import com.jaiden.steorra.core.network.bedrock.packet.ResourcePacksInfoPacket;
import com.jaiden.steorra.core.network.bedrock.packet.RespawnPacket;
import com.jaiden.steorra.core.network.bedrock.packet.ServerToClientHandshakePacket;
import com.jaiden.steorra.core.network.bedrock.packet.ServerboundLoadingScreenPacket;
import com.jaiden.steorra.core.network.bedrock.packet.SetCommandsEnabledPacket;
import com.jaiden.steorra.core.network.bedrock.packet.SetDifficultyPacket;
import com.jaiden.steorra.core.network.bedrock.packet.SetLocalPlayerAsInitializedPacket;
import com.jaiden.steorra.core.network.bedrock.packet.SetPlayerGameTypePacket;
import com.jaiden.steorra.core.network.bedrock.packet.SetTimePacket;
import com.jaiden.steorra.core.network.bedrock.packet.StartGamePacket;
import com.jaiden.steorra.core.network.bedrock.packet.TextPacket;
import com.jaiden.steorra.core.network.bedrock.packet.UpdatePlayerGameTypePacket;
import com.jaiden.steorra.core.network.bedrock.packet.VoxelShapesPacket;
import com.jaiden.steorra.core.network.bedrock.registry.BedrockBlockRuntimeRegistry;
import com.jaiden.steorra.core.player.BuildingInventory;
import com.jaiden.steorra.core.player.ItemRegistry;
import com.jaiden.steorra.core.player.PlayerCollision;
import com.jaiden.steorra.core.player.SteorraPlayer;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

import java.security.KeyPair;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLongFieldUpdater;
import java.util.function.Consumer;
import javax.crypto.SecretKey;

public final class BedrockSession implements BlockChangeListener, BlockBreakProgressListener {
    final SessionBuilding building = new SessionBuilding(this);
    final SessionChunks chunks = new SessionChunks(this);
    final GameplayMetrics gameplayMetrics = new GameplayMetrics();
    final SessionCombat combat = new SessionCombat(this);
    final SessionForms forms = new SessionForms(this);
    final SessionHazards hazards = new SessionHazards(this);
    final SessionInventory inventory = new SessionInventory(this);
    final SessionMovement movement = new SessionMovement(this);
    final SessionProjectiles projectiles = new SessionProjectiles(this);
    final SessionSurvival survival = new SessionSurvival(this);
    final SessionStacks stacks = new SessionStacks(this);
    final SessionRequests requests = new SessionRequests(this);
    final SessionClient client = new SessionClient(this);
    final SessionTracking tracking = new SessionTracking(this);

    private static final AtomicLongFieldUpdater<BedrockSession> LOCATION_EPOCH =
            AtomicLongFieldUpdater.newUpdater(BedrockSession.class, "locationEpoch");
    private static final int MAX_PACKET_SIZE = 8 * 1024 * 1024;
    private static final int MAX_PACKETS_PER_BATCH = 1024;
    private static final BedrockAuthService AUTH_SERVICE = new BedrockAuthService();
    private static final Set<String> PLAYER_COMMANDS = Set.of("steorra.command.help", "steorra.command.list",
            "steorra.command.tps", "steorra.command.uptime", "steorra.command.version",
            "steorra.command.spawn", "steorra.command.status", "steorra.command.ping");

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
    private final NetworkPolicy.Bucket settingsRequests = new NetworkPolicy.Bucket(4, 2);
    private final NetworkPolicy.Bucket chatMessages = new NetworkPolicy.Bucket(6, 4);
    private final NetworkPolicy.Bucket commands = new NetworkPolicy.Bucket(5, 2);
    private final NetworkPolicy.Bucket diagnostics = new NetworkPolicy.Bucket(5, 10);
    private final NetworkPolicy.Bucket packRequests = new NetworkPolicy.Bucket(32, 1);
    private long joinStarted = System.nanoTime();
    private NetworkPolicy.Admission admission;
    private final NetworkTraffic traffic = new NetworkTraffic();
    private final CompletableFuture<Void> closed = new CompletableFuture<>();
    private boolean closing;
    private boolean packRequested;
    private int lastPosition;
    final BedrockTransport transport;
    private EventBus eventBus;
    private final BedrockSidebar sidebar = new BedrockSidebar();
    private State state = State.AWAITING_NETWORK_SETTINGS;
    private boolean disconnecting;
    private SteorraPlayer.SpawnPosition pendingRespawn;
    private boolean respawnReadySent;
    private boolean compressionEnabled;
    private BedrockEncryption encryption;
    private BedrockIdentity identity;
    private boolean resourcePackStackSent;
    private boolean clientSupportsBlobCache;
    private volatile long locationEpoch;
    private Integer clientLoadingScreenId;
    World currentWorld;
    SteorraPlayer player;
    BedrockPlayerTracker playerTracker;
    BedrockBlockRuntimeRegistry blockRuntimeIds;
    private CompletableFuture<SteorraPlayer> joiningPlayer;
    BuildingStorage storage;
    World pendingWorldChange;
    final SessionTravel travel = new SessionTravel(this);
    final CommandSender commandSender = new CommandSender() {
        @Override public void sendMessage(String message) {
            transport.execute(() -> {
                if (player != null && player.initialized() && !transport.isClosed()) {
                    sendPacket(TextPacket.raw(message), true);
                }
            });
        }

        @Override public boolean hasPermission(String permission) {
            if (permission.isEmpty() || isOperator()) return true;
            if (identity == null || !identity.authenticated()) return false;
            var server = Server.getInstance();
            boolean fallback = PLAYER_COMMANDS.contains(permission) || server != null && server.getPluginManager() != null
                    && server.getPluginManager().grantedByDefault(permission);
            return policy.access().permission(identity.xuid(), permission, fallback);
        }

        @Override public java.util.UUID playerId() { return identity.identity(); }
    };

    public BedrockSession(BedrockTransport transport) {
        this(transport, AUTH_SERVICE);
    }

    BedrockSession(BedrockTransport transport, BedrockAuthService authentication) {
        this(transport, authentication, NetworkPolicy.current());
    }

    public BedrockSession(BedrockTransport transport, NetworkPolicy policy) {
        this(transport, AUTH_SERVICE, policy);
    }

    private BedrockSession(BedrockTransport transport, BedrockAuthService authentication, NetworkPolicy policy) {
        this.policy = policy;
        this.packets = policy.packetBudget();
        this.authentication = authentication;
        this.transport = transport;
        Server server = Server.getInstance();
        eventBus = server == null ? null : server.getEventBus();
    }

    public State state() {
        return state;
    }

    boolean clientSupportsBlobCache() {
        return clientSupportsBlobCache;
    }

    public BedrockIdentity identity() {
        return identity;
    }

    public PlayerAuthInputPacket lastPlayerAuthInput() {
        return movement.lastPlayerAuthInput;
    }

    public void handleBatch(byte[] batchPayload) {
        if (disconnecting || transport.isClosed()) return;
        long receivedAt = System.nanoTime();
        traffic.receive(batchPayload.length, receivedAt);
        policy.traffic.receive(batchPayload.length, receivedAt);
        if (batchPayload.length == 0 || batchPayload.length > MAX_PACKET_SIZE
                || !inboundBytes.take(batchPayload.length, System.nanoTime()))
            throw new IllegalArgumentException("Inbound batch limit");
        if (encryption != null) {
            TimingsProfiler.startSection("Decrypt");
            try {
                batchPayload = encryption.decrypt(batchPayload);
            } finally {
                TimingsProfiler.endSection("Decrypt");
            }
        }
        if (compressionEnabled) {
            TimingsProfiler.startSection("Decompress");
            try {
                batchPayload = decompressBatch(batchPayload);
            } finally {
                TimingsProfiler.endSection("Decompress");
            }
        }
        if (batchPayload.length == 0 || !decodedBytes.take(batchPayload.length, System.nanoTime()))
            throw new IllegalArgumentException("Decoded batch limit");
        TimingsProfiler.startSection("Batch");
        try {
            decodeBatch(batchPayload);
        } finally {
            TimingsProfiler.endSection("Batch");
        }
    }

    private byte[] decompressBatch(byte[] payload) {
        if (payload.length == 0) {
            throw new IllegalArgumentException("Empty compressed Bedrock batch");
        }

        int algorithm = payload[0] & 0xFF;
        byte[] body = Arrays.copyOfRange(payload, 1, payload.length);
        return switch (algorithm) {
            case BedrockProtocol.COMPRESSION_HEADER_NONE -> body;
            case BedrockProtocol.COMPRESSION_HEADER_ZLIB -> BedrockCompression.decompressZlib(body);
            case BedrockProtocol.COMPRESSION_HEADER_SNAPPY ->
                    throw new IllegalArgumentException("Client sent Snappy although Steorra negotiated zlib");
            default -> throw new IllegalArgumentException("Unknown Bedrock compression header 0x" +
                    Integer.toHexString(algorithm));
        };
    }

    private void decodeBatch(byte[] payload) {
        ByteBuf buffer = Unpooled.wrappedBuffer(payload);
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

    private int lastJoinPacket;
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
        if (player == null || !player.initialized()) lastJoinPacket = packetId;
        int senderSubClient = (header >>> 10) & 0x03;
        int targetSubClient = (header >>> 12) & 0x03;

        String section = switch (packetId) {
            case BedrockProtocol.REQUEST_CHUNK_RADIUS_PACKET -> "RequestChunkRadius (0x45)";
            case BedrockProtocol.PLAYER_AUTH_INPUT_PACKET -> "PlayerAuthInput (0x90)";
            default -> "Packet 0x" + Integer.toHexString(packetId);
        };
        TimingsProfiler.startSection(section);
        try {
            dispatchGamePacket(packetId, senderSubClient, targetSubClient, packet);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("Malformed Bedrock game packet 0x"
                    + Integer.toHexString(packetId) + ": " + exception.getMessage(), exception);
        } finally {
            TimingsProfiler.endSection(section);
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
        if (packetId == BedrockProtocol.INVENTORY_TRANSACTION_PACKET && !inventory.acceptTransaction()) return;
        switch (packetId) {
            case BedrockProtocol.MOVE_PLAYER_PACKET, BedrockProtocol.UPDATE_BLOCK_PACKET,
                    BedrockProtocol.LEVEL_EVENT_PACKET, BedrockProtocol.SET_ACTOR_MOTION_PACKET,
                    BedrockProtocol.SET_ACTOR_LINK_PACKET, BedrockProtocol.SET_HEALTH_PACKET,
                    BedrockProtocol.SET_SPAWN_POSITION_PACKET, BedrockProtocol.CHANGE_DIMENSION_PACKET -> {
                return;
            }
        }
        if (packetId == BedrockProtocol.PLAYER_SKIN_PACKET && !client.allowSkinChange()) return;
        if (packetId == BedrockProtocol.CLIENT_MOVEMENT_PREDICTION_SYNC_PACKET && state != State.PLAY) return;
        if (packetId == BedrockProtocol.ITEM_STACK_REQUEST_PACKET && state != State.PLAY) return;
        BedrockPacket decoded;
        try {
            decoded = BedrockPacketCodec.decode(packetId, packet);
        } catch (StackPackets.UnsupportedAction unsupported) {
            stacks.handle(java.util.List.of(new StackPackets.Request(unsupported.id, java.util.List.of())));
            return;
        }
        if (decoded instanceof ClientRequests request) {
            requests.handle(request);
        } else if (decoded instanceof RequestNetworkSettingsPacket request) {
            handleRequestNetworkSettings(request);
        } else if (decoded instanceof LoginPacket login) {
            handleLogin(login);
        } else if (decoded instanceof ClientCacheStatusPacket status) {
            clientSupportsBlobCache = status.supported();
        } else if (decoded instanceof ResourcePackClientResponsePacket response) {
            handleResourcePackClientResponse(response);
        } else if (decoded instanceof ResourcePackChunkRequestPacket request) {
            handleResourcePackChunkRequest(request);
        } else if (decoded instanceof RequestChunkRadiusPacket requestChunkRadius) {
            chunks.handleRequestChunkRadius(requestChunkRadius);
        } else if (decoded instanceof SetLocalPlayerAsInitializedPacket initialized) {
            handleSetLocalPlayerAsInitialized(initialized);
        } else if (decoded instanceof ServerboundLoadingScreenPacket loadingScreen) {
            handleServerboundLoadingScreen(loadingScreen);
        } else if (decoded instanceof BedrockForms.SettingsRequest) {
            if (state == State.PLAY && currentWorld != null && settingsRequests.take(1, System.nanoTime()))
                sendPacket(BedrockForms.settings(currentWorld, SessionCombat.pvpEnabled()), true);
        } else if (decoded instanceof BedrockForms.Response response) {
            forms.handleResponse(response);
        } else if (decoded instanceof PlayerSkinPacket change) {
            client.changeSkin(change);
        } else if (decoded instanceof LevelSoundEventPacket sound) {
            client.sound(sound);
        } else if (decoded instanceof StackPackets.Requests stackRequests) {
            stacks.handle(stackRequests.entries());
        } else if (decoded instanceof InteractPacket interact) {
            inventory.handleInteract(interact);
        } else if (decoded instanceof PlayerActionPacket playerAction) {
            movement.handlePlayerAction(playerAction);
        } else if (decoded instanceof RespawnPacket respawn) {
            handleRespawnRequest(respawn);
        } else if (decoded instanceof AnimatePacket animation) {
            movement.handleAnimate(animation);
        } else if (decoded instanceof BedrockInventory.AnvilDamage) {
            return;
        } else if (decoded instanceof ClientMovementPredictionSyncPacket prediction) {
            movement.handlePredictionSync(prediction);
        } else if (decoded instanceof PlayerAuthInputPacket playerAuthInput) {
            movement.handlePlayerAuthInput(playerAuthInput);
        } else if (decoded instanceof BedrockInventory.Equipment equipment) {
            if (player != null && equipment.actorId() == player.entityRuntimeId()) {
                inventory.handleHotbarSelection(equipment.hotbarSlot(), equipment.container());
            }
        } else if (decoded instanceof BedrockInventory.Selection selection) {
            if (selection.select()) inventory.handleHotbarSelection(selection.slot(), selection.container());
        } else if (decoded instanceof BedrockInventory.CursorDrag drag) {
            if (!drag.started()) inventory.flushInventoryCorrection();
        } else if (decoded instanceof ActorEventPacket event) {
            client.actorEvent(event);
        } else if (decoded instanceof BedrockInventory.Attack attack) {
            combat.handleMeleeAttack(attack);
        } else if (decoded instanceof BedrockInventory.ActorUse use) {
            combat.interact(use);
        } else if (decoded instanceof BedrockInventory.Transaction transaction) {
            inventory.handleTransaction(transaction);
        } else if (decoded instanceof BedrockInventory.CloseContainer close) {
            inventory.closeInventory(close);
        } else if (decoded instanceof TextPacket text) {
            handleText(text);
        } else if (decoded instanceof BedrockCommands.Request request) {
            if (request.playerOrigin()) handleCommand(request.command());
        } else if (decoded instanceof NetworkStackLatencyPacket ping) {
            client.latency(ping);
        } else if (decoded instanceof BedrockInventory.ArmorVisibility visibility) {
            client.setArmorHidden(visibility.hidden());
        } else if (decoded instanceof BedrockInventory.FurnaceOptions options) {
            if ((state == State.PLAY || state == State.AWAITING_START_GAME)
                    && options.type() == BedrockInventory.FurnaceOptions.FURNACE) inventory.furnaceOptions = options;
        } else if (decoded instanceof BedrockInventory.ScreenOptions options) {
            if (state == State.PLAY || state == State.AWAITING_START_GAME) inventory.options = options;
        } else if (decoded instanceof BlockPickRequestPacket pick) {
            inventory.pickBlock(pick);
        } else if (decoded instanceof RequestAbilityPacket request) {
            client.ability(request);
        } else if (decoded instanceof EmoteListPacket list) {
            client.equipEmotes(list);
        } else if (decoded instanceof EmotePacket emote) {
            client.emote(emote);
        } else if (decoded instanceof SetPlayerGameTypePacket) {
            if (state == State.PLAY && player != null && player.initialized()) sendCurrentGameMode();
        } else if (decoded instanceof PacketViolationWarningPacket warning) {
            if (!diagnostics.take(1, System.nanoTime())) return;
            System.out.printf("[Bedrock] Client reported packet violation for 0x%X (type=%d, severity=%d): %s%n",
                    warning.offendingPacketId(), warning.type(), warning.severity(),
                    warning.context().replaceAll("[\\p{Cc}\\p{Cf}]", " "));
        } else if (diagnostics.take(1, System.nanoTime())) {
            System.out.println("[Bedrock] Unhandled game packet 0x" + Integer.toHexString(packetId) +
                    " (" + packet.readableBytes() + " payload bytes, state=" + state + ")");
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
        TimingsProfiler.startSection("Authentication");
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
            TimingsProfiler.endSection("Authentication");
        }
    }

    private void finishAuthentication(BedrockIdentity authenticatedIdentity, SecretKey secretKey, String handshakeJwt) {
        if (disconnecting || transport.isClosed() || state != State.AUTHENTICATING) {
            return;
        }

        recordIdentity(authenticatedIdentity);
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
        recordIdentity(authenticatedIdentity);
        beginResourcePacks();
    }

    private void recordIdentity(BedrockIdentity authenticatedIdentity) {
        identity = authenticatedIdentity;
        client.skin = PlayerSkinPacket.Skin.login(identity.clientData());
        System.out.println("[Auth] Verified " + identity.displayName() +
                " xuid=" + identity.xuid() +
                " gameVersion=" + identity.gameVersion() +
                " device=" + identity.deviceModel());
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
        String denial = policy.access().denial(identity);
        if (denial != null) {
            disconnect(denial);
            return;
        }
        state = State.RESOURCE_PACKS;
        publish(Stage.PACKS, 0);
        sendPacket(new PlayStatusPacket(PlayStatusPacket.LOGIN_SUCCESS), true);
        var server = Server.getInstance();
        var pack = server == null ? null : server.getNativeItemPack();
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
                var server = Server.getInstance();
                var pack = server == null ? null : server.getNativeItemPack();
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
        var server = Server.getInstance();
        var pack = server == null ? null : server.getNativeItemPack();
        if (!packRequested || resourcePackStackSent || !packRequests.take(1, System.nanoTime())
                || state != State.RESOURCE_PACKS || pack == null
                || !pack.matches(request.packId())
                || request.chunk() < 0 || request.chunk() >= pack.chunkCount())
            throw new IllegalArgumentException("Invalid item resource pack chunk request");
        var bytes = pack.chunk(request.chunk());
        sendPacket(new ResourcePackChunkDataPacket(request.packId(), request.chunk(),
                (long) request.chunk() * NativeItemPack.CHUNK_SIZE, bytes), true);
        policy.sentPackChunk(bytes.length);
    }

    public String gameplaySummary() {
        return gameplayMetrics.summary(System.nanoTime());
    }

    public NetworkTraffic.Snapshot traffic() { return traffic.snapshot(System.nanoTime()); }

    private void publish(Stage stage, int position) {
        if (eventBus != null && identity != null)
            eventBus.call(new BedrockSessionEvent(identity.identity(), transport.transportName(), stage, position));
    }

    public String connectionMetrics() {
        String network = transport.connectionMetrics();
        return (network.isEmpty() ? "" : network + " | ") + "Loop wait peak " + hazards.peakWaitMillis() + " ms";
    }

    public String clientLatencySummary() {
        return client.latencyMonitor.summary(System.nanoTime()) + requests.performance();
    }

    public void checkConnection() {
        if (disconnecting || transport.isClosed()) return;
        long now = System.nanoTime();
        if (state == State.PLAY) {
            if (buildingReady()) {
                var probe = client.latencyMonitor.probe(now);
                if (probe != null) sendPacket(probe, true);
            }
            return;
        }
        checkLogin();
    }

    public void checkLogin() {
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
                String denial = policy.access().denial(identity);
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
                disconnect(java.util.Objects.requireNonNullElse(policy.access().denial(identity), "Please reconnect."));
            }
            case EXPIRED -> {
                disconnect("Login queue expired. Please reconnect.");
            }
        }
    }

    private void beginStartGame() {
        state = State.PREPARING_START_GAME;
        Server server = Server.getInstance();
        eventBus = server.getEventBus();
        if (eventBus != null) {
            var login = new PlayerLoginEvent(identity.identity(), identity.displayName(), identity.xuid());
            eventBus.call(login);
            if (login.isCancelled()) {
                disconnect(login.denialMessage());
                return;
            }
        }
        World defaultWorld = server.getDefaultWorld();
        var players = server.getPlayerManager();
        var remoteAddress = transport.remoteAddress();
        playerTracker = server.getBedrockPlayers();
        blockRuntimeIds = server.getBedrockBlockRuntimeRegistry();
        chunks.chunkPreparation = server.getChunkPreparation();
        var ready = new CompletableFuture<SteorraPlayer>();
        joiningPlayer = ready;
        if (!chunks.chunkPreparation.tryExecuteJoin(() -> {
            if (ready.isCancelled()) return;
            SteorraPlayer candidate = null;
            try {
                candidate = players.register(identity, remoteAddress, defaultWorld);
                candidate.setWorldGameMode(server.getWorldGameMode());
                candidate.prepareJoinPosition();
                if (!ready.complete(candidate)) players.unregister(candidate);
            } catch (RuntimeException exception) {
                try {
                    if (candidate != null) players.unregister(candidate);
                } finally {
                    ready.completeExceptionally(exception);
                }
            }
        })) {
            joiningPlayer = null;
            transport.close("Server terrain queue is full. Please reconnect.");
            return;
        }
        chunks.trackChunkStream(true);
        ready.whenComplete((ignored, failure) -> chunks.scheduleChunkStream());
    }

    boolean joinPending() {
        return joiningPlayer != null;
    }

    void completePendingJoin() {
        var ready = joiningPlayer;
        if (ready == null || !ready.isDone()) return;
        player = ready.join();
        joiningPlayer = null;
        sendStartGame(Server.getInstance());
    }

    void enterPlay() {
        sendPacket(new PlayStatusPacket(PlayStatusPacket.PLAYER_SPAWN), true);
        state = State.PLAY;
    }

    private void sendStartGame(Server server) {
        state = State.AWAITING_START_GAME;
        World world = player.world();
        StartGamePacket startGame = StartGamePacket.forWorld(
                world,
                player.entityUniqueId(),
                player.entityRuntimeId(),
                server.getTickCount(),
                player.gameMode(),
                player.x(),
                player.y(),
                player.z(),
                player.pitch(),
                player.yaw()
        );
        sendWorldBootstrap(startGame, world.dayTime());
        sendAbilities();
        survival.sendVitals(0, true);
        movement.updatePlayerActorData(false, BedrockPlayerMovement.breathing(player, movement.posture));
        inventory.sendInventoryBootstrap();
        System.out.println("[Bedrock] Sent StartGame + registries for world '" + world.name()
                + "'; waiting for RequestChunkRadius");
    }

    void sendWorldBootstrap(StartGamePacket startGame, int dayTime) {
        sendPacket(JigsawStructureDataPacket.empty(), true);
        sendPacket(new VoxelShapesPacket(), true);
        sendPacket(startGame, true);
        sendPacket(new BedrockInventory.ItemRegistry(), true);

        sendPacket(AvailableActorIdentifiersPacket.supportedActors(), true);
        sendPacket(new BiomeDefinitionListPacket(), true);

        sendPacket(new SetTimePacket(dayTime), true);
        chunks.syncWeather();
        sendBatch(BedrockBatch.encodeGroup(List.of(new SetCommandsEnabledPacket(true),
                new SetDifficultyPacket(startGame.settings().difficulty()))));
    }

    void syncWorldTime() {
        chunks.syncWorldTime();
    }

    void scheduleChunkStream() {
        chunks.scheduleChunkStream();
    }

    private void handleServerboundLoadingScreen(ServerboundLoadingScreenPacket packet) {
        if (state != State.AWAITING_START_GAME && state != State.PLAY) {
            throw new IllegalArgumentException("ServerboundLoadingScreen received in state " + state);
        }

        switch (packet.type()) {
            case ServerboundLoadingScreenPacket.TYPE_UNKNOWN -> clientLoadingScreenId = packet.loadingScreenId();
            case ServerboundLoadingScreenPacket.TYPE_START_LOADING_SCREEN -> clientLoadingScreenId = packet.loadingScreenId();
            case ServerboundLoadingScreenPacket.TYPE_END_LOADING_SCREEN -> {
                if (clientLoadingScreenId != null && packet.loadingScreenId() != null
                        && !clientLoadingScreenId.equals(packet.loadingScreenId())) {
                    throw new IllegalArgumentException("Loading-screen id mismatch: expected "
                            + clientLoadingScreenId + " but client ended " + packet.loadingScreenId());
                }
                clientLoadingScreenId = null;
            }
            default -> throw new IllegalArgumentException("Unknown loading-screen type " + packet.type());
        }
    }

    void scheduleHazardTick() {
        hazards.scheduleHazardTick();
    }

    private void handleSetLocalPlayerAsInitialized(SetLocalPlayerAsInitializedPacket packet) {
        if (state != State.PLAY) {
            throw new IllegalArgumentException("SetLocalPlayerAsInitialized received in state " + state);
        }
        if (player == null || packet.runtimeEntityId() != player.entityRuntimeId()) {
            throw new IllegalArgumentException("Unexpected local-player runtime ID " + packet.runtimeEntityId());
        }
        if (player.initialized()) return;
        player.markInitialized();
        publish(Stage.PLAYING, 0);
        System.out.println("[Bedrock] Local player initialized: " + player.username());
        if (blockRuntimeIds != null) inventory.sendCatalogues();
        survival.restoreEffects();
        var server = Server.getInstance();
        if (server != null) sendAvailableCommands(server.getCommandManager());
        if (blockRuntimeIds != null) inventory.sendBuildingInventory(true);
        tracking.refreshStorage();
        if (playerTracker != null) playerTracker.join(this, playerSnapshot());
        if (eventBus != null) eventBus.call(new PlayerJoinEvent(player));
        tracking.refreshMobView();
    }

    void publishPlayerState() {
        if (playerTracker != null) playerTracker.update(this, playerSnapshot());
    }

    BedrockPlayerTracker.Snapshot playerSnapshot() {
        int selected = player.selectedSlot();
        var heldItem = BedrockBuilding.stack(player, selected, blockRuntimeIds);
        return BedrockPlayerTracker.Snapshot.capture(player, movement.lastActorData, heldItem, selected,
                inventory.armorEquipment(), combat.descendingSince, survival.effectLevel(SplashPotion.STRENGTH), survival.effectLevel(SplashPotion.WEAKNESS), client.skin);
    }

    boolean buildingReady() {
        return !disconnecting && state == State.PLAY && player != null && player.initialized() && player.alive()
                && pendingWorldChange == null && currentWorld == player.world() && blockRuntimeIds != null;
    }

    void sendInventoryBootstrap() {
        inventory.sendInventoryBootstrap();
    }

    boolean canBuild() {
        int mode = player.gameMode();
        return mode == 0 || mode == 1 || mode == 5;
    }

    boolean canUseInventory() {
        return pendingWorldChange == null && (canBuild() || player.gameMode() == 2);
    }

    void scheduleSignUpdate(World world, BlockPosition pos) {
        forms.scheduleSignUpdate(world, pos);
    }

    void show(SteorraPlayer actor, PluginScreen screen, CompletableFuture<OptionalInt> result) {
        forms.show(actor, screen, result);
    }

    void scheduleMobExperience(com.jaiden.steorra.core.gameplay.MobManager.Mob mob) {
        tracking.scheduleMobExperience(mob);
    }

    void scheduleExperienceSync(SteorraPlayer collector) {
        tracking.scheduleExperienceSync(collector);
    }

    void scheduleMobViewRefresh() {
        tracking.scheduleMobViewRefresh();
    }

    void schedulePlayerViewRefresh() {
        tracking.schedulePlayerViewRefresh();
    }

    void relaySwing(World world, AnimatePacket animation) {
        tracking.relaySwing(world, animation);
    }

    void relayVitalEvent(World world, ActorEventPacket event) {
        tracking.relayVitalEvent(world, event);
    }

    void handleText(TextPacket packet) {
        if (packet.type() != TextPacket.Type.CHAT || state != State.PLAY || player == null
                || !player.initialized() || playerTracker == null) return;
        if (packet.message().length() > 1024) return;
        String message = packet.message().strip();
        if (message.startsWith("/")) {
            handleCommand(message);
            return;
        }
        if (!message.isEmpty() && message.codePointCount(0, message.length()) <= 256
                && message.codePoints().noneMatch(Character::isISOControl) && chatMessages.take(1, System.nanoTime())) {
            if (eventBus != null) {
                var event = new PlayerChatEvent(player, message);
                eventBus.call(event);
                if (event.isCancelled()) return;
                message = event.message();
            }
            if (message.codePointCount(0, message.length()) <= 256 && message.codePoints().noneMatch(Character::isISOControl))
                playerTracker.chat(this, message);
        }
    }

    private void sendAvailableCommands(CommandManager commands) {
        var entries = new ArrayList<BedrockCommands.Entry>();
        for (var command : commands.getCommands(commandSender)) {
            boolean takesArguments = !command.getUsage().equals("/" + command.getName());
            entries.add(new BedrockCommands.Entry(command.getName().toLowerCase(Locale.ROOT),
                    command.getDescription(), takesArguments, command.getOverloads()));
            for (String alias : command.getAliases()) {
                if (alias.matches("[a-zA-Z0-9_-]+")) {
                    entries.add(new BedrockCommands.Entry(alias.toLowerCase(Locale.ROOT),
                            command.getDescription(), takesArguments, command.getOverloads()));
                }
            }
        }
        sendPacket(new BedrockCommands.Available(entries), true);
    }

    void refreshAvailableCommands() {
        transport.execute(() -> {
            Server server = Server.getInstance();
            if (state == State.PLAY && player != null && player.initialized() && server != null)
                sendAvailableCommands(server.getCommandManager());
        });
    }

    private boolean isOperator() {
        var server = Server.getInstance();
        return server != null && server.getOperatorStore() != null && server.getOperatorStore().isOperator(identity);
    }

    void sendAbilities() {
        sendPacket(new BedrockInventory.Abilities(player.entityUniqueId(), player.gameMode(), isOperator(), client.flying()), true);
    }

    void sendCurrentGameMode() {
        sendPacket(new UpdatePlayerGameTypePacket(player.gameMode(), player.entityUniqueId(), player.inputTick()), true);
        sendAbilities();
    }

    public void refreshOperatorPermissions() {
        transport.execute(() -> {
            var server = Server.getInstance();
            if (server == null || player == null || !player.initialized() || transport.isClosed()) return;
            sendAbilities();
            sendAvailableCommands(server.getCommandManager());
        });
    }

    public void giveItem(BuildingInventory.Stack stack, Consumer<Boolean> result) {
        transport.execute(() -> {
            if (!buildingReady() || !canUseInventory() || transport.isClosed()
                    || BedrockBuilding.stack(currentWorld, stack, blockRuntimeIds).itemId() == 0) {
                result.accept(false);
                return;
            }
            if (player.insertItem(stack, true).count() != 0) {
                result.accept(false);
                return;
            }
            inventory.sendBuildingInventory(false);
            publishPlayerState();
            result.accept(true);
        });
    }

    public void teleportByCommand(SteorraPlayer actor, PlayerLocation target, boolean checkBlocks, Consumer<Boolean> result) {
        float feet = target.y() - BedrockProtocol.PLAYER_POSITION_OFFSET;
        if (!PlayerCollision.insideHorizontalBounds(target.x(), target.z())
                || !target.world().rules().containsPlayer(target.x(), target.z())
                || feet < target.world().settings().minY() || feet >= target.world().settings().maxY() + 1) {
            result.accept(false);
            return;
        }
        travel.teleport(actor, target, checkBlocks, result);
    }

    void finishCommandTeleport() {
        advanceLocationEpoch();
        if (playerTracker != null) playerTracker.clearHook(this);
        survival.resetNutritionTimer();
        combat.fallTracker.reset();
        movement.posture = Posture.STANDING;
        hazards.resetAirAndContact();
        movement.resetInput();
        combat.resetAttackState();
        movement.sendTeleport(player.inputTick());
        refreshTeleportView();
    }

    public void clearByCommand(SteorraPlayer actor, int material, int data, int limit, Consumer<Integer> result) {
        if (material < -1 || data < -1 || limit < -1) throw new IllegalArgumentException("Invalid clear filter");
        transport.execute(() -> {
            if (!canTravel(actor) || !buildingReady()) {
                result.accept(-1);
                return;
            }
            result.accept(new InventoryClear(this, material, data, limit).apply(actor));
        });
    }

    public void changeGameMode(int mode, Consumer<Boolean> result) {
        transport.execute(() -> {
            if (!buildingReady() || transport.isClosed()) {
                result.accept(false);
                return;
            }
            if (eventBus != null && mode != player.gameMode()) {
                var event = new PlayerGameModeChangeEvent(player, player.gameMode(), mode);
                eventBus.call(event);
                if (event.isCancelled()) {
                    result.accept(false);
                    return;
                }
            }
            inventory.closeActiveInventory();
            building.blockBreakProcessor.reset(currentWorld);
            combat.fallTracker.reset();
            survival.resetNutritionTimer();
            inventory.selectScreenOptions(player.gameMode(), mode);
            player.setCommandGameMode(mode);
            client.resetFlight();
            if (!player.takesSurvivalDamage()) {
                hazards.clearFire();
            }
            sendPacket(new SetPlayerGameTypePacket(player.gameMode()), true);
            sendCurrentGameMode();
            survival.sendVitals(player.inputTick(), true);
            if (mode == 1 && inventory.catalogue().isEmpty()) inventory.sendCreativeCatalogue();
            inventory.sendInventoryBootstrap();
            movement.updatePlayerActorData(false, BedrockPlayerMovement.breathing(player, movement.posture));
            publishPlayerState();
            result.accept(true);
        });
    }

    void teleport(SteorraPlayer requested, World world, BlockPosition feet,
                  java.util.function.BooleanSupplier guard, CompletableFuture<Boolean> result) {
        transport.execute(() -> {
            try {
                if (transport.isClosed() || disconnecting || !buildingReady() || player != requested
                        || currentWorld != world || movement.awaitingTeleport || result.isCancelled()
                        || !PlayerCollision.safeLanding(world, feet)) {
                    result.complete(false);
                    return;
                }
                var target = new PlayerLocation(world, feet.x() + 0.5F,
                        feet.y() + BedrockProtocol.PLAYER_POSITION_OFFSET, feet.z() + 0.5F, player.yaw(), player.pitch());
                if (eventBus != null) {
                    var from = new PlayerLocation(world, player.x(), player.y(), player.z(), player.yaw(), player.pitch());
                    var event = new PlayerTeleportEvent(player, from, target);
                    eventBus.call(event);
                    if (event.isCancelled()) {
                        result.complete(false);
                        return;
                    }
                }
                if (result.isCancelled() || !guard.getAsBoolean() || !PlayerCollision.safeLanding(world, feet)) {
                    result.complete(false);
                    return;
                }
                inventory.closeActiveInventory();
                moveToDestination(player.inputTick(), false, target);
                result.complete(true);
            } catch (RuntimeException error) {
                result.completeExceptionally(error);
            }
        });
    }

    void finishExchange(SteorraPlayer actor, PlayerLocation destination) {
        transport.execute(() -> {
            if (!canTravel(actor) || !destination.isInWorld(currentWorld)) return;
            inventory.closeActiveInventory();
            moveToDestination(actor.inputTick(), false, destination);
            publishPlayerState();
        });
    }

    public void teleportToSpawn() {
        transport.execute(() -> {
            if (!buildingReady() || transport.isClosed()) return;
            if (eventBus != null) {
                var spawn = currentWorld.spawn();
                var event = new PlayerTeleportEvent(player,
                        new PlayerLocation(currentWorld, player.x(), player.y(), player.z(), player.yaw(), player.pitch()),
                        new PlayerLocation(currentWorld, spawn.x() + 0.5F,
                                spawn.y() + BedrockProtocol.PLAYER_POSITION_OFFSET, spawn.z() + 0.5F,
                                player.yaw(), player.pitch()));
                eventBus.call(event);
                if (event.isCancelled()) return;
            }
            if (inventory.openContainer != null) inventory.closeBlockInventory(true);
            moveToWorldSpawn(player.inputTick(), false);
            commandSender.sendMessage("Teleported to spawn.");
        });
    }

    private void handleCommand(String text) { handleCommand(text, false); }

    void handleCommand(String text, boolean silent) {
        var server = Server.getInstance();
        if (server == null || state != State.PLAY || player == null || !player.initialized()
                || text.isBlank() || text.length() > 1000 || text.codePoints().anyMatch(Character::isISOControl)
                || !commands.take(1, System.nanoTime())) return;
        server.getScheduler().runSyncTask(new SyncTask() {
            @Override public void run() {
                if (transport.isClosed()) return;
                executePlayerCommand(server.getCommandManager(), text, silent);
            }
        });
    }

    void executePlayerCommand(CommandManager manager, String text, boolean silent) {
        var command = new PlayerCommandEvent(player, text);
        if (eventBus != null) eventBus.call(command);
        if (command.isCancelled()) return;
        CommandSender sender = !silent ? commandSender : new CommandSender() {
            @Override public void sendMessage(String message) { }
            @Override public boolean hasPermission(String node) { return commandSender.hasPermission(node); }
            @Override public java.util.UUID playerId() { return commandSender.playerId(); }
        };
        manager.executeCommand(sender, command.command());
    }

    void setSidebar(Sidebar next) {
        transport.execute(() -> {
            if (state == State.PLAY && player != null && player.initialized() && !transport.isClosed()) {
                sidebar.update(next, packet -> sendPacket(packet, true));
            }
        });
    }

    void relayText(World world, TextPacket text) {
        transport.execute(() -> {
            if (player != null && player.initialized() && currentWorld == world) sendPacket(text, true);
        });
    }

    @Override
    public void onBlockChanged(BlockChange change) {
        transport.execute(() -> chunks.sendBlockChangeIfVisible(change));
    }

    @Override
    public void onBlockBreakProgress(BlockBreakProgress progress) {
        transport.execute(() -> chunks.sendBlockBreakProgressIfVisible(progress));
    }

    public CompletableFuture<Void> shutdown() {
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

    public void close() {
        if (closing) return;
        closing = true;
        try {
            if (player != null && !player.initialized() && !player.closed()) {
                System.out.println("[Bedrock] Join ended before local player initialization (state=" + state
                        + ", worldAttached=" + (currentWorld != null) + ", chunksSent=" + chunks.sentDuringJoin
                        + ", largestChunkBatch=" + chunks.largestJoinBatch + ", lastClientPacket=0x"
                        + Integer.toHexString(lastJoinPacket) + ")");
            }
            closePlayer();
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

    private void closePlayer() {
        disconnecting = true;
        travel.close();
        Server server = Server.getInstance();
        if (player != null && player.initialized() && eventBus != null) {
            var quit = new PlayerQuitEvent(player, server != null && !server.isRunning());
            eventBus.call(quit);
            if (!quit.serverStopping() && quit.shouldDropInventory()) combat.dropDeathLoot();
        }
        if (player != null && player.initialized() && !player.closed()
                && (inventory.hasOpenWindow() || player.activeInventory().cursor().count() > 0)) {
            inventory.settleWindow(inventory.equipmentOpen() ? 3 : inventory.craftingGridWidth(), false);
        }
        if (playerTracker != null) playerTracker.leave(this);
        tracking.playerView.clear();
        World world = currentWorld;
        if (world != null) building.blockBreakProcessor.reset(world);
        detachWorld();
        SteorraPlayer closingPlayer = player;
        var ready = joiningPlayer;
        joiningPlayer = null;
        if (ready != null && !ready.cancel(false) && !ready.isCompletedExceptionally()) {
            closingPlayer = ready.getNow(closingPlayer);
        }
        player = null;
        if (closingPlayer != null && server != null && server.getPlayerManager() != null) {
            server.getPlayerManager().unregister(closingPlayer);
        }
    }

    void attachWorld(World world) {
        if (currentWorld == world) return;
        detachWorld();
        currentWorld = world;
        currentWorld.addBlockChangeListener(this);
        currentWorld.addBlockBreakProgressListener(this);
        Server server = Server.getInstance();
        BuildingStorage defaultStorage = server == null ? null : server.getBuildingStorage(world);
        if (defaultStorage != null && defaultStorage.world() == world) {
            storage = defaultStorage;
            storage.listen(tracking.storageListener);
        }
    }

    public void transferToWorld(SteorraPlayer requestedPlayer, World target, Consumer<Boolean> result) {
        travel.request(requestedPlayer, target, null, null, result);
    }

    boolean canTravel(SteorraPlayer actor) {
        return !disconnecting && !transport.isClosed() && state == State.PLAY && actor != null
                && player == actor && actor.initialized() && actor.alive() && !actor.closed()
                && currentWorld != null && actor.world() == currentWorld;
    }

    void prepareDeparture() {
        inventory.closeActiveInventory();
        projectiles.setDrawingBow(null);
        building.blockBreakProcessor.reset(currentWorld);
    }

    public void giveItem(SteorraPlayer requestedPlayer, BuildingInventory.Stack stack,
                         Consumer<BuildingInventory.Stack> result) {
        transport.execute(() -> {
            if (state != State.PLAY || player != requestedPlayer || player == null || !player.initialized()
                    || pendingWorldChange != null || transport.isClosed()) {
                result.accept(stack);
                return;
            }
            var remainder = player.insertItem(stack, false);
            if (!remainder.equals(stack)) {
                inventory.sendBuildingInventory(false);
                publishPlayerState();
            }
            result.accept(remainder);
        });
    }

    void arrive(World target) {
        tracking.removeWorldActors();
        attachWorld(target);
        if (playerTracker != null) playerTracker.clearHook(this);
        advanceLocationEpoch();
        hazards.finishTransfer();
        survival.syncEffects();
        combat.fallTracker.reset();
        movement.posture = Posture.STANDING;
        hazards.resetAirAndContact();
        movement.resetInput();
        combat.resetAttackState();
        sendPacket(new SetTimePacket(target.dayTime()), true);
        chunks.syncWeather();
        movement.sendTeleport(movement.lastPlayerInputTick);
        movement.updatePlayerActorData(false, true);
        chunks.updateChunkView(SessionChunks.SPAWN_CHUNK_RADIUS);
    }

    private void detachWorld() {
        forms.finishScreen(-1);
        chunks.trackChunkStream(false);
        chunks.preparingChunks.clear();
        if (storage != null) storage.unlisten(tracking.storageListener);
        storage = null;
        inventory.detachWorld();
        tracking.clearEntities();
        forms.closeSignEditor();
        tracking.mobView.clear();
        World world = currentWorld;
        currentWorld = null;
        if (world != null) {
            if (!world.closed()) {
                for (ChunkPos position : chunks.chunkView.positions()) {
                    world.releaseChunk(position.x(), position.z());
                }
            }
            world.removeBlockChangeListener(this);
            world.removeBlockBreakProgressListener(this);
        }
        chunks.chunkView.clear();
    }

    void receiveMelee(BedrockSession source, World world) {
        combat.receiveMelee(source, world);
    }

    void receiveMobStrike(long runtimeId) {
        combat.receiveMobStrike(runtimeId);
    }

    void receiveExplosion(World world, float x, float y, float z, float power) {
        combat.receiveExplosion(world, x, y, z, power);
    }

    void receiveProjectileHit(World world, long shooterId, int damage) {
        combat.receiveProjectileHit(world, shooterId, damage);
    }

    void receiveProjectileHit(World world, long shooterId, int damage, float vx, float vz, int punch, boolean flame) {
        combat.receiveProjectileHit(world, shooterId, damage, vx, vz, punch, flame);
    }

    void logout(SteorraPlayer expected, java.util.function.BooleanSupplier guard, CompletableFuture<Boolean> result) {
        transport.execute(() -> {
            try {
                if (result.isDone() || transport.isClosed() || disconnecting || player != expected
                        || !buildingReady() || movement.awaitingTeleport || !guard.getAsBoolean()) {
                    result.complete(false);
                    return;
                }
                disconnect("Logged out safely.");
                result.complete(true);
            } catch (RuntimeException error) {
                result.completeExceptionally(error);
            }
        });
    }

    boolean hasPermission(SteorraPlayer actor, String node) {
        return player == actor && commandSender.hasPermission(node);
    }

    public void kick(String reason) {
        transport.execute(() -> {
            if (!disconnecting && !transport.isClosed()) disconnect(reason);
        });
    }

    void disconnect(String message) {
        disconnecting = true;
        try {
            sendPacket(new DisconnectPacket(message), true);
        } finally {
            transport.execute(() -> transport.close(message));
        }
    }

    private void handleRespawnRequest(RespawnPacket request) {
        if (!disconnecting && state == State.PLAY && pendingRespawn != null && !respawnReadySent
                && player != null && !player.alive() && currentWorld != null
                && request.state() == RespawnPacket.CLIENT_READY_TO_SPAWN
                && (request.playerRuntimeId() == 0 || request.playerRuntimeId() == player.entityRuntimeId())) {
            respawnReadySent = true;
            sendRespawnPosition(RespawnPacket.READY_TO_SPAWN);
        }
    }

    void beginRespawn() {
        pendingRespawn = player.spawnPosition();
        respawnReadySent = false;
        sendRespawnPosition(RespawnPacket.SEARCHING_FOR_SPAWN);
    }

    private void sendRespawnPosition(int respawnState) {
        sendPacket(new RespawnPacket(pendingRespawn.x(), pendingRespawn.y(), pendingRespawn.z(),
                respawnState, player.entityRuntimeId()), true);
    }

    void moveToWorldSpawn(long tick, boolean respawning) {
        moveToDestination(tick, respawning, null);
    }

    private void moveToDestination(long tick, boolean respawning, PlayerLocation target) {
        survival.setEating(null);
        projectiles.setDrawingBow(null);
        if (playerTracker != null) playerTracker.clearHook(this);
        advanceLocationEpoch();
        if (respawning) {
            survival.clearEffects();
            combat.resetAfterRespawn();
        }
        survival.resetNutritionTimer();
        building.blockBreakProcessor.reset(currentWorld);
        combat.fallTracker.reset();
        if (target == null) {
            player.moveToWorld(currentWorld);
            player.updateInput(player.x(), player.y(), player.z(), player.pitch(), player.yaw(), player.headYaw(),
                    player.onGround(), tick);
        } else {
            player.updateInput(target.x(), target.y(), target.z(), target.pitch(), target.yaw(), target.yaw(), true, tick);
        }
        movement.posture = Posture.STANDING;
        hazards.resetAirAndContact();
        if (respawning) {
            hazards.clearFire();
        }
        movement.resetInput();
        combat.resetAttackState();
        if (respawning) {
            player.restoreFullHealth();
            player.resetHunger();
            if (!respawnReadySent || pendingRespawn == null || pendingRespawn.x() != player.x()
                    || pendingRespawn.y() != player.y() || pendingRespawn.z() != player.z()) {
                sendPacket(new RespawnPacket(player.x(), player.y(), player.z(),
                        RespawnPacket.READY_TO_SPAWN, player.entityRuntimeId()), true);
            }
            pendingRespawn = null;
            respawnReadySent = false;
            survival.sendVitals(tick, true);
            if (blockRuntimeIds != null) {
                inventory.sendBuildingInventory(true);
                inventory.sendArmorInventory();
                inventory.sendCursor(player.activeInventory());
            }
        }
        movement.sendTeleport(tick);
        if (respawning && eventBus != null)
            eventBus.call(new PlayerRespawnEvent(player, new PlayerLocation(currentWorld,
                    player.x(), player.y(), player.z(), player.yaw(), player.pitch())));
        refreshTeleportView();
    }

    private void refreshTeleportView() {
        movement.updatePlayerActorData(false, BedrockPlayerMovement.breathing(player, movement.posture));
        chunks.updateChunkView(SessionChunks.SPAWN_CHUNK_RADIUS);
    }

    void landPearl(BedrockPlayerTracker.Projectile shot, float x, float y, float z) {
        projectiles.landPearl(shot, x, y, z);
    }

    void splash(BedrockPlayerTracker.Projectile shot, float x, float y, float z, boolean direct) {
        projectiles.splash(shot, x, y, z, direct);
    }

    void applyEffect(SteorraPlayer expected, SplashPotion potion, int ticks) {
        survival.applyEffect(expected, potion, ticks);
    }

    void handleFoodUse(BedrockInventory.ItemUse use, long now) {
        survival.handleFoodUse(use, now);
    }

    void startBowUse(BedrockInventory.ItemUse use, long now) {
        projectiles.startBowUse(use, now);
    }

    void releaseBow(BedrockInventory.ItemRelease release, long now) {
        projectiles.releaseBow(release, now);
    }

    private void sendResourcePackStackOnce() {
        if (resourcePackStackSent) {
            return;
        }
        resourcePackStackSent = true;
        var server = Server.getInstance();
        var pack = server == null ? null : server.getNativeItemPack();
        sendPacket(pack == null ? ResourcePackStackPacket.empty()
                : new ResourcePackStackPacket(true,
                        List.of(new ResourcePackStackPacket.Entry(pack.id().toString(), pack.version(), "")),
                        BedrockProtocol.MINECRAFT_VERSION, false, false), true);
        System.out.println("[Bedrock] Sent ResourcePackStack");
    }

    public void sendPacket(BedrockPacket packet, boolean compressed) {
        if (compressed && !compressionEnabled) {
            throw new IllegalStateException("Cannot send a compressed Bedrock packet before NetworkSettings");
        }
        sendBatch(BedrockBatch.encode(packet, compressed));
    }

    void sendBatch(byte[] transportBody) {
        if (encryption != null) {
            transportBody = encryption.encrypt(transportBody);
        }

        transport.sendBatch(transportBody);
        long now = System.nanoTime();
        traffic.send(transportBody.length, now);
        policy.traffic.send(transportBody.length, now);
    }

    void advanceLocationEpoch() {
        LOCATION_EPOCH.incrementAndGet(this);
    }

    boolean disconnecting() {
        return disconnecting;
    }

    boolean compressionEnabled() {
        return compressionEnabled;
    }

    long locationEpoch() {
        return locationEpoch;
    }

    EventBus events() {
        return eventBus;
    }
}
