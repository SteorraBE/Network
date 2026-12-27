package com.jaiden.steorra.core.network.bedrock;

import com.jaiden.steorra.core.network.NetworkPolicy;
import com.jaiden.steorra.api.plugin.PluginScreen;
import com.jaiden.steorra.api.event.PlayerScreenSelectEvent;
import com.jaiden.steorra.api.event.PlayerHotbarChangeEvent;
import com.jaiden.steorra.api.event.PlayerGameModeChangeEvent;
import java.util.OptionalInt;
import com.jaiden.steorra.core.world.Portals;
import com.jaiden.steorra.core.world.PortalLink;
import com.jaiden.steorra.api.world.BlockBreakProgress;
import com.jaiden.steorra.api.command.CommandManager;
import com.jaiden.steorra.api.command.CommandSender;
import com.jaiden.steorra.api.scheduler.SyncTask;
import com.jaiden.steorra.api.world.BlockBreakProgressListener;
import com.jaiden.steorra.api.world.BlockChange;
import com.jaiden.steorra.api.world.BlockChangeListener;
import com.jaiden.steorra.api.world.BlockPosition;
import com.jaiden.steorra.api.plugin.Sidebar;
import com.jaiden.steorra.api.world.ChunkPos;
import com.jaiden.steorra.api.world.World;
import com.jaiden.steorra.api.event.EventBus;
import com.jaiden.steorra.api.event.PlayerThrowEvent;
import com.jaiden.steorra.core.gameplay.ActivePotion;
import com.jaiden.steorra.core.gameplay.SplashPotion;
import com.jaiden.steorra.core.gameplay.Brewing;
import com.jaiden.steorra.core.network.bedrock.packet.MobEffectPacket;
import com.jaiden.steorra.api.event.PlayerBlockBreakEvent;
import com.jaiden.steorra.api.event.PlayerBlockPlaceEvent;
import com.jaiden.steorra.api.event.PlayerBlockInteractEvent;
import com.jaiden.steorra.api.event.PlayerPvPDamageEvent;
import com.jaiden.steorra.api.event.PlayerPvPHitEvent;
import com.jaiden.steorra.api.event.PlayerJoinEvent;
import com.jaiden.steorra.api.event.PlayerQuitEvent;
import com.jaiden.steorra.api.event.PlayerChatEvent;
import com.jaiden.steorra.api.event.PlayerLoginEvent;
import com.jaiden.steorra.api.event.PlayerCommandEvent;
import com.jaiden.steorra.api.event.PlayerLocation;
import com.jaiden.steorra.api.event.PlayerMoveEvent;
import com.jaiden.steorra.api.event.PlayerTeleportEvent;
import com.jaiden.steorra.api.event.PlayerDeathEvent;
import com.jaiden.steorra.api.event.PlayerRespawnEvent;
import com.jaiden.steorra.api.event.PlayerWorldChangeEvent;
import com.jaiden.steorra.api.item.EnchantmentRegistry;
import com.jaiden.steorra.api.item.EnchantmentRegistry.DamageKind;
import com.jaiden.steorra.core.player.PlayerCollision.ContactHazard;
import com.jaiden.steorra.api.event.PlayerDamageEvent;
import com.jaiden.steorra.api.event.PlayerHealEvent;
import com.jaiden.steorra.api.event.PlayerItemUseEvent;
import com.jaiden.steorra.api.event.BlockBreakCompleteEvent;
import com.jaiden.steorra.api.event.BlockPlaceCompleteEvent;
import com.jaiden.steorra.api.event.InventoryOpenEvent;
import com.jaiden.steorra.api.event.InventoryCloseEvent;
import com.jaiden.steorra.api.event.InventoryTransactionEvent;
import com.jaiden.steorra.api.event.InventoryMoveItemEvent;
import com.jaiden.steorra.api.event.InventoryPickupEvent;
import com.jaiden.steorra.api.event.PlayerItemPickupEvent;
import com.jaiden.steorra.api.event.PlayerItemDropEvent;
import com.jaiden.steorra.api.event.PlayerArmorChangeEvent;
import com.jaiden.steorra.api.event.ItemCraftEvent;
import com.jaiden.steorra.api.event.ItemConsumeEvent;
import com.jaiden.steorra.core.Server;
import com.jaiden.steorra.core.gameplay.PlayerBlockBreakProcessor;
import com.jaiden.steorra.core.gameplay.BlockAttachments;
import com.jaiden.steorra.core.gameplay.ChestPair;
import com.jaiden.steorra.core.gameplay.HopperTransfers;
import com.jaiden.steorra.core.gameplay.BuildingStorage;
import com.jaiden.steorra.core.gameplay.ExperienceOrb;
import com.jaiden.steorra.core.gameplay.Bucket;
import com.jaiden.steorra.core.gameplay.CraftingRecipe;
import com.jaiden.steorra.core.gameplay.CombatSettings;
import com.jaiden.steorra.core.gameplay.FurnaceState;
import com.jaiden.steorra.core.gameplay.EquipmentWorkstation;
import com.jaiden.steorra.core.gameplay.WorkstationOffer;
import com.jaiden.steorra.core.player.PlayerInventory;
import com.jaiden.steorra.core.network.bedrock.packet.BedrockForms;
import com.jaiden.steorra.api.event.BlockGrowEvent;
import com.jaiden.steorra.core.gameplay.Crop;
import com.jaiden.steorra.core.gameplay.WheatFarming;
import com.jaiden.steorra.core.gameplay.MobSpecies;
import com.jaiden.steorra.core.gameplay.MobManager;
import com.jaiden.steorra.core.gameplay.block.MiningTool;
import com.jaiden.steorra.core.TimingsProfiler;
import com.jaiden.steorra.core.network.bedrock.auth.BedrockAuthService;
import com.jaiden.steorra.core.network.bedrock.auth.BedrockIdentity;
import com.jaiden.steorra.core.network.bedrock.crypto.BedrockCrypto;
import com.jaiden.steorra.core.network.bedrock.crypto.BedrockEncryption;
import com.jaiden.steorra.core.network.bedrock.packet.AnimatePacket;
import com.jaiden.steorra.core.network.bedrock.packet.BedrockPacket;
import com.jaiden.steorra.core.network.bedrock.packet.BedrockCommands;
import com.jaiden.steorra.core.network.bedrock.packet.BedrockInventory;
import com.jaiden.steorra.core.network.bedrock.packet.BedrockPacketCodec;
import com.jaiden.steorra.core.network.bedrock.packet.AvailableActorIdentifiersPacket;
import com.jaiden.steorra.core.network.bedrock.packet.BiomeDefinitionListPacket;
import com.jaiden.steorra.core.network.bedrock.packet.ChunkRadiusUpdatedPacket;
import com.jaiden.steorra.core.network.bedrock.packet.ChangeDimensionPacket;
import com.jaiden.steorra.core.network.bedrock.packet.CorrectPlayerMovePredictionPacket;
import com.jaiden.steorra.core.network.bedrock.packet.InteractPacket;
import com.jaiden.steorra.core.network.bedrock.packet.JigsawStructureDataPacket;
import com.jaiden.steorra.core.network.bedrock.packet.LevelEventPacket;
import com.jaiden.steorra.core.network.bedrock.packet.LoginPacket;
import com.jaiden.steorra.core.network.bedrock.packet.MovePlayerPacket;
import com.jaiden.steorra.core.network.bedrock.packet.NetworkChunkPublisherUpdatePacket;
import com.jaiden.steorra.core.network.bedrock.packet.NetworkSettingsPacket;
import com.jaiden.steorra.core.network.bedrock.packet.PacketViolationWarningPacket;
import com.jaiden.steorra.core.network.bedrock.packet.PlayStatusPacket;
import com.jaiden.steorra.core.network.bedrock.packet.PlayerActionPacket;
import com.jaiden.steorra.core.network.bedrock.packet.PlayerActionType;
import com.jaiden.steorra.core.network.bedrock.packet.PlayerActorDataPacket;
import com.jaiden.steorra.core.network.bedrock.packet.PlayerAuthInputPacket;
import com.jaiden.steorra.core.network.bedrock.packet.PlayerAttributesPacket;
import com.jaiden.steorra.core.network.bedrock.packet.PlayerExperiencePacket;
import com.jaiden.steorra.core.network.bedrock.packet.ActorEventPacket;
import com.jaiden.steorra.core.network.bedrock.packet.DeathInfoPacket;
import com.jaiden.steorra.core.network.bedrock.packet.DisconnectPacket;
import com.jaiden.steorra.core.network.bedrock.packet.RespawnPacket;
import com.jaiden.steorra.core.network.bedrock.packet.RequestChunkRadiusPacket;
import com.jaiden.steorra.core.network.bedrock.packet.RemoveActorPacket;
import com.jaiden.steorra.core.network.bedrock.packet.AddActorPacket;
import com.jaiden.steorra.core.network.bedrock.packet.MoveActorAbsolutePacket;
import com.jaiden.steorra.core.network.bedrock.packet.RequestNetworkSettingsPacket;
import com.jaiden.steorra.core.network.bedrock.packet.ClientCacheStatusPacket;
import com.jaiden.steorra.core.network.bedrock.packet.ResourcePackClientResponsePacket;
import com.jaiden.steorra.core.network.bedrock.packet.ResourcePackStackPacket;
import com.jaiden.steorra.core.network.bedrock.packet.ResourcePacksInfoPacket;
import com.jaiden.steorra.core.network.bedrock.packet.ResourcePackDataInfoPacket;
import com.jaiden.steorra.core.network.bedrock.packet.ResourcePackChunkRequestPacket;
import com.jaiden.steorra.core.network.bedrock.packet.ResourcePackChunkDataPacket;
import com.jaiden.steorra.core.network.bedrock.packet.ServerboundLoadingScreenPacket;
import com.jaiden.steorra.core.network.bedrock.packet.ServerToClientHandshakePacket;
import com.jaiden.steorra.core.network.bedrock.packet.SetActorMotionPacket;
import com.jaiden.steorra.core.network.bedrock.packet.SetCommandsEnabledPacket;
import com.jaiden.steorra.core.network.bedrock.packet.SetDifficultyPacket;
import com.jaiden.steorra.core.network.bedrock.packet.SetLocalPlayerAsInitializedPacket;
import com.jaiden.steorra.core.network.bedrock.packet.SetPlayerGameTypePacket;
import com.jaiden.steorra.core.network.bedrock.packet.UpdatePlayerGameTypePacket;
import com.jaiden.steorra.core.network.bedrock.packet.SetTimePacket;
import com.jaiden.steorra.core.network.bedrock.packet.StartGamePacket;
import com.jaiden.steorra.core.network.bedrock.packet.TextPacket;
import com.jaiden.steorra.core.network.bedrock.packet.UpdateBlockPacket;
import com.jaiden.steorra.core.network.bedrock.packet.VoxelShapesPacket;
import com.jaiden.steorra.core.network.bedrock.registry.BedrockBlockRuntimeRegistry;
import com.jaiden.steorra.core.network.bedrock.world.BedrockChunkPreparation;
import com.jaiden.steorra.core.network.bedrock.world.BedrockChunkPreparation.PreparedChunk;
import com.jaiden.steorra.core.network.bedrock.BedrockPlayerMovement.Posture;
import com.jaiden.steorra.core.player.ChunkView;
import com.jaiden.steorra.core.player.BuildingHotbar;
import com.jaiden.steorra.core.player.ItemRegistry;
import com.jaiden.steorra.core.player.BuildingInventory;
import com.jaiden.steorra.core.player.SurvivalSlots;
import com.jaiden.steorra.core.player.PlayerCollision;
import com.jaiden.steorra.core.player.PlayerCollision.HeatContact;
import com.jaiden.steorra.core.player.PlayerHunger;
import com.jaiden.steorra.core.player.SteorraPlayer;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

import javax.crypto.SecretKey;
import java.security.KeyPair;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLongFieldUpdater;
import java.util.function.Consumer;

public final class BedrockSession implements BlockChangeListener, BlockBreakProgressListener {
    private static final AtomicLongFieldUpdater<BedrockSession> LOCATION_EPOCH =
            AtomicLongFieldUpdater.newUpdater(BedrockSession.class, "locationEpoch");
    private static final int MAX_PACKET_SIZE = 8 * 1024 * 1024;
    private static final int MAX_PACKETS_PER_BATCH = 1024;
    private static final long CORRECTION_INTERVAL = TimeUnit.MILLISECONDS.toNanos(125);
    private static final long TELEPORT_RETRY_INTERVAL = TimeUnit.SECONDS.toNanos(1);
    private static final long FOOD_USE_TIME = TimeUnit.MILLISECONDS.toNanos(1450);
    private static final long FOOD_USE_TIMEOUT = TimeUnit.SECONDS.toNanos(4);
    private static final long NUTRITION_INTERVAL = TimeUnit.SECONDS.toNanos(4);
    private static final long MOB_FEED_INTERVAL = TimeUnit.MILLISECONDS.toNanos(200);
    private static final int DROWNING_DAMAGE_INTERVAL = 20;
    private static final int LAVA_DAMAGE_INTERVAL = 10;
    private static final int BURN_DAMAGE_INTERVAL = 20;
    private static final int FIRE_BURN_DURATION = 160;
    private static final int LAVA_BURN_DURATION = 300;
    private static final int SPAWN_CHUNK_RADIUS = 2;
    private static final int STREAM_CHUNKS_PER_TICK = 16;
    private static final int CHUNK_LOOKAHEAD = 32;
    private static final long STREAM_BATCH_NANOS = TimeUnit.MILLISECONDS.toNanos(8);
    private static final BedrockAuthService AUTH_SERVICE = new BedrockAuthService();
    private static final Set<String> PLAYER_COMMANDS = Set.of("steorra.command.help", "steorra.command.list",
            "steorra.command.tps", "steorra.command.uptime", "steorra.command.version",
            "steorra.command.spawn", "steorra.command.status");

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

    private final NetworkPolicy policy = NetworkPolicy.current();
    private final NetworkPolicy.Bucket packets = policy.packetBudget();
    private final NetworkPolicy.Bucket inboundBytes = new NetworkPolicy.Bucket(16 * 1024 * 1024, 2);
    private final NetworkPolicy.Bucket decodedBytes = new NetworkPolicy.Bucket(32 * 1024 * 1024, 2);
    private boolean inventoryCorrectionPending;
    private final NetworkPolicy.Bucket inventoryCorrections = new NetworkPolicy.Bucket(2, 1);
    private final NetworkPolicy.Bucket transactions = new NetworkPolicy.Bucket(80, 1);
    private final NetworkPolicy.Bucket settingsRequests = new NetworkPolicy.Bucket(4, 2);
    private final NetworkPolicy.Bucket diagnostics = new NetworkPolicy.Bucket(5, 10);
    private final NetworkPolicy.Bucket packRequests = new NetworkPolicy.Bucket(32, 1);
    private final MovementBudget movementBudget = new MovementBudget();
    private long joinStarted = System.nanoTime();
    private boolean ownsAdmission;
    private final BedrockTransport transport;
    private final PlayerBlockBreakProcessor blockBreakProcessor = new PlayerBlockBreakProcessor(this::allowBreak);
    private EventBus eventBus;
    private final BedrockFallTracker fallTracker = new BedrockFallTracker();
    private Eating eating;
    private long nextNutritionNanos;
    private final ChunkView chunkView = new ChunkView();
    private final Map<ChunkPos, CompletableFuture<PreparedChunk>> preparingChunks = new HashMap<>();
    private final AtomicBoolean chunkStreamQueued = new AtomicBoolean();
    private final BedrockSidebar sidebar = new BedrockSidebar();
    private final BedrockPlayerView playerView = new BedrockPlayerView();
    private final AtomicBoolean playerViewRefreshQueued = new AtomicBoolean();
    private final BedrockMobView mobView = new BedrockMobView();
    private final AtomicBoolean mobViewRefreshQueued = new AtomicBoolean();
    private State state = State.AWAITING_NETWORK_SETTINGS;
    private boolean disconnecting;
    private SteorraPlayer.SpawnPosition pendingRespawn;
    private boolean respawnReadySent;
    private boolean compressionEnabled;
    private BedrockEncryption encryption;
    private BedrockIdentity identity;
    private boolean resourcePackStackSent;
    private boolean clientSupportsBlobCache;
    private PlayerAuthInputPacket lastPlayerAuthInput;
    private long lastPlayerInputTick;
    private boolean playerAuthInputSeen;
    private Posture posture = Posture.STANDING;
    private short air = PlayerActorDataPacket.MAX_AIR;
    private int drowningTicks;
    private int respirationTicks;
    private int contactCooldown;
    private int heatCooldown;
    private int regenerationTicks;
    private int poisonTicks;
    private final java.util.Random combatRandom = new java.util.Random();
    private int burnTicks;
    private final Map<SplashPotion, ActivePotion> effects = new java.util.EnumMap<>(SplashPotion.class);
    private volatile long locationEpoch;
    private long lastThrowNanos;
    private long lastRodUse;
    private final Map<Long, FishingHook> visibleHooks = new HashMap<>();
    private BowDraw drawingBow;
    private final AtomicBoolean hazardTickQueued = new AtomicBoolean();
    private PlayerActorDataPacket lastActorData;
    private long lastCorrectionNanos;
    private boolean awaitingTeleport;
    private long lastTeleportNanos;
    private Integer clientLoadingScreenId;
    private World currentWorld;
    private int acceptedChunkRadius = 1;
    private SteorraPlayer player;
    private BedrockPlayerTracker playerTracker;
    private BedrockBlockRuntimeRegistry blockRuntimeIds;
    private BedrockChunkPreparation chunkPreparation;
    private CompletableFuture<SteorraPlayer> joiningPlayer;
    private long lastSwingNanos;
    private long lastMeleeAttemptNanos;
    private long lastMobFeedNanos;
    private long lastHostileHitNanos;
    private long lastMeleeHitNanos;
    private long lastArrowHitNanos;
    private long descendingSince;
    private boolean sprintReset;
    private boolean playerInventoryOpen;
    private int lastWindowId;
    private BuildingStorage storage;
    private World pendingWorldChange;
    private long pendingWorldChangeNanos;
    private final Runnable storageListener = this::scheduleStorageRefresh;
    private final AtomicBoolean storageRefreshQueued = new AtomicBoolean();
    private final Map<Long, ExperienceOrb> visibleOrbs = new HashMap<>();
    private final Map<Long, BuildingStorage.Drop> visibleDrops = new HashMap<>();
    private final Map<Long, BuildingStorage.PrimedTnt> visibleTnt = new HashMap<>();
    private final Map<Long, BedrockPlayerTracker.Projectile> visibleProjectiles = new HashMap<>();
    private BlockPosition openContainer;
    private ChestPair openPair;
    private int containerId;
    private List<BuildingInventory.Stack> sentBlockContents;
    private ContainerKind containerKind;
    private FurnaceState sentFurnace;
    private WorkstationMenu workstation;
    private int nextFormId;
    private PluginScreen pluginScreen;
    private CompletableFuture<OptionalInt> screenResult;
    private int pluginFormId;
    private SignEditor signEditor;
    private final CommandSender commandSender = new CommandSender() {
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
        return lastPlayerAuthInput;
    }

    public void handleBatch(byte[] batchPayload) {
        if (disconnecting || transport.isClosed()) return;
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
            while (!disconnecting && buffer.isReadable()) {
                if (++packetCount > MAX_PACKETS_PER_BATCH) {
                    throw new IllegalArgumentException("Too many packets in one Bedrock batch");
                }

                int packetLength = BedrockBinary.readUnsignedVarInt(buffer);
                if (packetLength <= 0 || packetLength > MAX_PACKET_SIZE || packetLength > buffer.readableBytes()) {
                    throw new IllegalArgumentException("Invalid Bedrock packet length " + packetLength);
                }
                if (!packets.take(1, System.nanoTime())) throw new IllegalArgumentException("Packet rate limit");
                handleGamePacket(buffer.readSlice(packetLength));
            }
        } finally {
            buffer.release();
        }
    }

    private void handleGamePacket(ByteBuf packet) {
        int header = BedrockBinary.readUnsignedVarInt(packet);
        if ((header & ~0x3fff) != 0) throw new IllegalArgumentException("Invalid packet header");
        int packetId = header & BedrockProtocol.PACKET_ID_MASK;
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
        if (packetId == BedrockProtocol.INVENTORY_TRANSACTION_PACKET && !transactions.take(1, System.nanoTime())) {
            inventoryCorrectionPending = true;
            return;
        }
        BedrockPacket decoded = BedrockPacketCodec.decode(packetId, packet);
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
        } else if (decoded instanceof RequestChunkRadiusPacket requestChunkRadius) {
            handleRequestChunkRadius(requestChunkRadius);
        } else if (decoded instanceof SetLocalPlayerAsInitializedPacket initialized) {
            handleSetLocalPlayerAsInitialized(initialized);
        } else if (decoded instanceof ServerboundLoadingScreenPacket loadingScreen) {
            handleServerboundLoadingScreen(loadingScreen);
        } else if (decoded instanceof BedrockForms.SettingsRequest) {
            if (state == State.PLAY && currentWorld != null && settingsRequests.take(1, System.nanoTime()))
                sendPacket(BedrockForms.settings(currentWorld, pvpEnabled()), true);
        } else if (decoded instanceof BedrockForms.Response response) {
            if (pluginScreen instanceof PluginScreen.Form form && response.id() == pluginFormId) {
                int value = -1;
                if (response.value() != null) {
                    try { value = Integer.parseInt(response.value().strip()); }
                    catch (NumberFormatException ignored) {}
                }
                finishScreen(value >= 0 && value < form.buttons().size() ? value : -1);
            } else if (signEditor != null && response.id() == signEditor.id()) handleSignEdit(response);
            else handleWorkstation(response);
        } else if (decoded instanceof InteractPacket interact) {
            handleInteract(interact);
        } else if (decoded instanceof PlayerActionPacket playerAction) {
            handlePlayerAction(playerAction);
        } else if (decoded instanceof RespawnPacket respawn) {
            handleRespawnRequest(respawn);
        } else if (decoded instanceof AnimatePacket animation) {
            handleAnimate(animation);
        } else if (decoded instanceof PlayerAuthInputPacket playerAuthInput) {
            handlePlayerAuthInput(playerAuthInput);
        } else if (decoded instanceof BedrockInventory.Equipment equipment) {
            if (player != null && equipment.actorId() == player.entityRuntimeId()) {
                handleHotbarSelection(equipment.hotbarSlot(), equipment.container());
            }
        } else if (decoded instanceof BedrockInventory.Selection selection) {
            if (selection.select()) handleHotbarSelection(selection.slot(), selection.container());
        } else if (decoded instanceof BedrockInventory.CursorDrag drag) {
            if (!drag.started()) flushInventoryCorrection();
        } else if (decoded instanceof BedrockInventory.Attack attack) {
            handleMeleeAttack(attack);
        } else if (decoded instanceof BedrockInventory.ActorUse use) {
            handleMobFeed(use);
        } else if (decoded instanceof BedrockInventory.Transaction transaction) {
            var release = transaction.itemRelease();
            if (release != null && release.hand() == BedrockInventory.ItemUse.MAIN_HAND
                    && eating != null && eating.slot() == release.slot()) setEating(null);
            if (release != null) releaseBow(release, System.nanoTime());
            if (buildingReady() && transaction.resync()) handleInventoryChanges(transaction);
            if (player != null) handleItemUse(transaction.itemUse(), player.yaw());
        } else if (decoded instanceof BedrockInventory.CloseContainer close) {
            closeInventory(close);
        } else if (decoded instanceof TextPacket text) {
            handleText(text);
        } else if (decoded instanceof BedrockCommands.Request request) {
            if (request.playerOrigin()) handleCommand(request.command());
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
        if (protocol == BedrockProtocol.PROTOCOL_VERSION) return true;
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
            BedrockIdentity authenticatedIdentity = AUTH_SERVICE.authenticate(packet);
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
        if (transport.isClosed() || state != State.AUTHENTICATING) {
            return;
        }

        recordIdentity(authenticatedIdentity);
        sendPacket(new ServerToClientHandshakePacket(handshakeJwt), true);
        encryption = new BedrockEncryption(secretKey);
        state = State.AWAITING_CLIENT_HANDSHAKE;
        System.out.println("[Crypto] ServerToClientHandshake sent; AES-CTR enabled for subsequent Bedrock batches");
    }

    private void finishTransportAuthentication(BedrockIdentity authenticatedIdentity) {
        if (transport.isClosed() || state != State.AUTHENTICATING) return;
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
        System.out.println("[Auth] Verified " + identity.displayName() +
                " xuid=" + identity.xuid() +
                " gameVersion=" + identity.gameVersion() +
                " device=" + identity.deviceModel());
    }

    private void failAuthentication(Exception exception) {
        if (transport.isClosed()) {
            return;
        }
        String message = exception.getMessage();
        System.out.println("[Auth] Login rejected: " + exception.getClass().getSimpleName() +
                (message == null ? "" : ": " + message));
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
        sendPacket(new PlayStatusPacket(PlayStatusPacket.LOGIN_SUCCESS), true);
        var pack = Server.getInstance().getNativeItemPack();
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
            case REFUSED -> transport.close("client refused resource packs");
            case SEND_PACKS -> {
                var pack = Server.getInstance().getNativeItemPack();
                if (pack != null) {
                    if (packet.packIds().stream().noneMatch(id -> id.startsWith(pack.id().toString())))
                        throw new IllegalArgumentException("Client requested an unknown resource pack");
                    sendPacket(new ResourcePackDataInfoPacket(packet.packIds().getFirst(), NativeItemPack.CHUNK_SIZE,
                            pack.chunkCount(), pack.size(), pack.sha256()), true);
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
                admit(policy.enter(identity, System.nanoTime()));
            }
        }
    }

    private void handleResourcePackChunkRequest(ResourcePackChunkRequestPacket request) {
        var server = Server.getInstance();
        var pack = server == null ? null : server.getNativeItemPack();
        if (!packRequests.take(1, System.nanoTime()) || state != State.RESOURCE_PACKS || pack == null
                || !request.packId().startsWith(pack.id().toString())
                || request.chunk() < 0 || request.chunk() >= pack.chunkCount())
            throw new IllegalArgumentException("Invalid item resource pack chunk request");
        sendPacket(new ResourcePackChunkDataPacket(request.packId(), request.chunk(),
                (long) request.chunk() * NativeItemPack.CHUNK_SIZE, pack.chunk(request.chunk())), true);
    }

    public void checkLogin() {
        if (state == State.PLAY || disconnecting || transport.isClosed()) return;
        long now = System.nanoTime();
        try {
            if (state == State.QUEUED) admit(policy.poll(identity.identity(), now));
            else if (now - joinStarted >= 45_000_000_000L) transport.close("join timed out");
        } catch (RuntimeException failure) {
            transport.close("login failed");
        }
    }

    private void admit(NetworkPolicy.Decision result) {
        switch (result) {
            case WAIT -> {
                ownsAdmission = true;
                state = State.QUEUED;
            }
            case ACCEPT -> {
                ownsAdmission = true;
                String denial = policy.access().denial(identity);
                if (denial != null) {
                    disconnect(denial);
                    return;
                }
                joinStarted = System.nanoTime();
                beginStartGame();
            }
            case FULL -> disconnect("Server and login queue are full.");
            case DUPLICATE -> disconnect("Already connected or queued.");
            case DENIED -> {
                ownsAdmission = false;
                disconnect(java.util.Objects.requireNonNullElse(policy.access().denial(identity), "Please reconnect."));
            }
            case EXPIRED -> {
                ownsAdmission = false;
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
        chunkPreparation = server.getChunkPreparation();
        var ready = new CompletableFuture<SteorraPlayer>();
        joiningPlayer = ready;
        if (!chunkPreparation.tryExecuteJoin(() -> {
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
        trackChunkStream(true);
        ready.whenComplete((ignored, failure) -> scheduleChunkStream());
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
        sendVitals(0, true);
        updatePlayerActorData(false, BedrockPlayerMovement.breathing(player, posture));
        sendInventoryBootstrap();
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
        syncWeather();
        sendPacket(new SetCommandsEnabledPacket(true), true);
        sendPacket(new SetDifficultyPacket(startGame.settings().difficulty()), true);
    }

    private World.Weather sentWeather = World.Weather.CLEAR;

    private void syncWeather() {
        if (currentWorld == null || currentWorld.weather() == sentWeather) return;
        var next = currentWorld.weather();
        if (sentWeather == World.Weather.THUNDER)
            sendPacket(new LevelEventPacket(LevelEventPacket.STOP_THUNDER, 0, 0, 0, 0), true);
        if (next == World.Weather.CLEAR)
            sendPacket(new LevelEventPacket(LevelEventPacket.STOP_RAIN, 0, 0, 0, 0), true);
        else {
            sendPacket(new LevelEventPacket(LevelEventPacket.START_RAIN, 0, 0, 0, 50000), true);
            if (next == World.Weather.THUNDER)
                sendPacket(new LevelEventPacket(LevelEventPacket.START_THUNDER, 0, 0, 0, 50000), true);
        }
        sentWeather = next;
    }

    void syncWorldTime() {
        transport.execute(() -> {
            if (!transport.isClosed() && state == State.PLAY && currentWorld != null) {
                sendPacket(new SetTimePacket(currentWorld.dayTime()), true);
                syncWeather();
            }
        });
    }

    private void handleRequestChunkRadius(RequestChunkRadiusPacket packet) {
        if (state != State.AWAITING_START_GAME && state != State.PLAY) {
            throw new IllegalArgumentException("RequestChunkRadius received in state " + state);
        }

        Server server = Server.getInstance();
        World world = player == null ? server.getDefaultWorld() : player.world();
        int requestedRadius = packet.radius();
        int clientMaxRadius = Math.max(1, packet.maxRadius());
        int radius = Math.min(Math.min(server.getMaxChunkRadius(), clientMaxRadius), Math.max(1, requestedRadius));
        sendPacket(new ChunkRadiusUpdatedPacket(radius), true);
        acceptedChunkRadius = radius;
        attachWorld(world);
        updateChunkView(state == State.AWAITING_START_GAME ? SPAWN_CHUNK_RADIUS : 0);
        if (state == State.AWAITING_START_GAME) finishSpawnWhenReady();
        else if (!transport.isClosed()) {
            System.out.println("[Bedrock] Refreshed world chunks; requestedRadius=" + requestedRadius +
                    " clientMaxRadius=" + clientMaxRadius + " acceptedRadius=" + radius);
        }
    }

    private void updateChunkView(int immediateRadius) {
        if (player == null) return;
        double yaw = Math.toRadians(player.yaw());
        updateChunkView(-Math.sin(yaw), Math.cos(yaw), immediateRadius);
    }

    private void updateChunkView(double forwardX, double forwardZ, int immediateRadius) {
        World world = currentWorld;
        if (world == null || world.closed() || player == null || transport.isClosed()) return;

        int publisherRadius = (int) Math.ceil((acceptedChunkRadius + 1) * Math.sqrt(2.0)) * 16;
        sendPacket(new NetworkChunkPublisherUpdatePacket(
                (int) Math.floor(player.x()),
                (int) Math.floor(player.y()),
                (int) Math.floor(player.z()),
                publisherRadius
        ), true);
        if (transport.isClosed()) return;
        var removed = chunkView.update(player.chunkX(), player.chunkZ(), acceptedChunkRadius, forwardX, forwardZ);
        for (ChunkPos position : removed) world.releaseChunk(position.x(), position.z());

        preparingChunks.clear();
        int radius = Math.min(acceptedChunkRadius, immediateRadius > 0 ? immediateRadius : acceptedChunkRadius);
        if (immediateRadius > 0) sendPendingChunks(radius, false);
        else preparePendingChunks(radius);
        trackChunkStream(chunkView.next() != null && !transport.isClosed());
        if (player != null && player.initialized()) {
            publishPlayerState();
            refreshSentChunkViews();
        }
    }

    void scheduleChunkStream() {
        if (!chunkStreamQueued.compareAndSet(false, true)) return;
        try {
            transport.execute(() -> {
                try {
                    if (transport.isClosed()) return;
                    if (state == State.PREPARING_START_GAME) {
                        var ready = joiningPlayer;
                        if (ready != null && ready.isDone()) {
                            player = ready.join();
                            joiningPlayer = null;
                            sendStartGame(Server.getInstance());
                        }
                    } else if (currentWorld != null && !currentWorld.closed() && state == State.AWAITING_START_GAME) {
                        sendPendingChunks(Math.min(acceptedChunkRadius, SPAWN_CHUNK_RADIUS), false);
                        finishSpawnWhenReady();
                    } else if (currentWorld != null && !currentWorld.closed() && state == State.PLAY) {
                        if (sendPendingChunks(acceptedChunkRadius, true) > 0) refreshSentChunkViews();
                    }
                } catch (RuntimeException exception) {
                    transport.close("Could not stream terrain: " + exception.getMessage());
                } finally {
                    trackChunkStream(!transport.isClosed() && (joiningPlayer != null
                            || chunkView.next() != null && currentWorld != null && !currentWorld.closed()));
                    chunkStreamQueued.set(false);
                }
            });
        } catch (RejectedExecutionException exception) {
            chunkStreamQueued.set(false);
            trackChunkStream(false);
        }
    }

    private void trackChunkStream(boolean pending) {
        if (playerTracker != null) playerTracker.trackChunkStream(this, pending);
    }

    private void finishSpawnWhenReady() {
        if (transport.isClosed() || isInChunkRadius(chunkView.next(), SPAWN_CHUNK_RADIUS)) return;
        sendPacket(new PlayStatusPacket(PlayStatusPacket.PLAYER_SPAWN), true);
        state = State.PLAY;
        System.out.println("[Bedrock] Spawn bootstrap complete for " + identity.displayName()
                + "; acceptedRadius=" + acceptedChunkRadius);
        preparePendingChunks(acceptedChunkRadius);
    }

    private boolean isInChunkRadius(ChunkPos position, int radius) {
        return position != null && Math.abs(position.x() - player.chunkX()) <= radius
                && Math.abs(position.z() - player.chunkZ()) <= radius;
    }

    private void preparePendingChunks(int radius) {
        if (chunkPreparation == null || transport.isClosed() || !transport.canSendChunks()) return;
        chunkView.visitPending(CHUNK_LOOKAHEAD, position -> {
            if (!isInChunkRadius(position, radius)) return false;
            return preparingChunks.computeIfAbsent(position, key -> chunkPreparation.tryPrepare(currentWorld, key)) != null;
        });
    }

    private void refreshSentChunkViews() {
        if (player == null || !player.initialized()) return;
        schedulePlayerViewRefresh();
        refreshMobView();
        refreshStorage();
    }

    private int sendPendingChunks(int radius, boolean paced) {
        if (!isInChunkRadius(chunkView.next(), radius) || transport.isClosed() || !transport.canSendChunks()) return 0;
        preparePendingChunks(radius);
        World world = currentWorld;
        int maxColumns = paced ? STREAM_CHUNKS_PER_TICK : CHUNK_LOOKAHEAD;
        long started = System.nanoTime();
        Map<ChunkPos, List<BlockPosition>> entities = null;
        int sent = 0;
        while (sent < maxColumns && !transport.isClosed() && transport.canSendChunks()) {
            ChunkPos position = chunkView.next();
            if (!isInChunkRadius(position, radius)) break;
            if (paced && sent > 0 && System.nanoTime() - started >= STREAM_BATCH_NANOS) break;
            var ready = preparingChunks.get(position);
            if (ready == null || !ready.isDone()) break;
            PreparedChunk prepared = ready.join();
            preparingChunks.remove(position);
            if (entities == null) {
                entities = storage == null ? Map.of() : storage.blockEntities().stream().collect(
                        java.util.stream.Collectors.groupingBy(pos -> new ChunkPos(pos.x() >> 4, pos.z() >> 4)));
            }
            if (!sendWorldChunk(world, position, prepared, entities.getOrDefault(position, List.of()))) break;
            sent++;
        }
        preparePendingChunks(radius);
        return sent;
    }

    private boolean sendWorldChunk(World world, ChunkPos position, PreparedChunk prepared, List<BlockPosition> entities) {
        world.retainChunk(position.x(), position.z());
        boolean sent = false;
        try {
            if (!prepared.isCurrent(world)) return false;
            if (!compressionEnabled) throw new IllegalStateException("Chunk before NetworkSettings");
            TimingsProfiler.startSection("Send chunks");
            try {
                sendBatch(prepared.batch());
                for (var pos : entities) {
                    if (transport.isClosed()) break;
                    if (storage.sign(pos) != null) sendSign(pos);
                    else sendChestData(pos);
                }
            } finally {
                TimingsProfiler.endSection("Send chunks");
            }
            if (transport.isClosed()) return false;
            chunkView.markSent(position);
            sent = true;
            return true;
        } finally {
            if (!sent && !world.closed()) world.releaseChunk(position.x(), position.z());
        }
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

    private void handleInteract(InteractPacket packet) {
        if (state != State.PLAY) {
            throw new IllegalArgumentException("Interact received in state " + state);
        }
        if (pendingWorldChange != null) return;
        InteractPacket.Position position = packet.position();
        if (position != null && (!Float.isFinite(position.x())
                || !Float.isFinite(position.y()) || !Float.isFinite(position.z()))) {
            throw new IllegalArgumentException("Interact contains a non-finite position");
        }
        if (packet.action() != InteractPacket.ACTION_OPEN_INVENTORY || !buildingReady()
                || (packet.targetRuntimeId() != 0 && packet.targetRuntimeId() != player.entityRuntimeId())
                || !canUseInventory() || openContainer != null || playerInventoryOpen) return;

        var inventoryPosition = new BlockPosition((int) Math.floor(player.x()),
                (int) Math.floor(player.y() - BedrockProtocol.PLAYER_POSITION_OFFSET),
                (int) Math.floor(player.z()));
        if (eventBus != null) {
            var event = new InventoryOpenEvent(player, currentWorld, inventoryPosition, "PLAYER");
            eventBus.call(event);
            if (event.isCancelled()) return;
        }

        setEating(null);
        playerInventoryOpen = true;
        var positionOnOpen = new BedrockBinary.BlockPosition(
                (int) Math.floor(player.x()), (int) Math.floor(player.y() - BedrockProtocol.PLAYER_POSITION_OFFSET),
                (int) Math.floor(player.z()));
        sendPacket(new BedrockInventory.OpenPlayerInventory(positionOnOpen), true);
        if (player.activeInventory().cursor().count() != 0) sendCursor(player.activeInventory());
        if (player.takesSurvivalDamage()) sendCraftingGrid();
    }

    private void closeInventory(BedrockInventory.CloseContainer packet) {
        if (openContainer != null && (packet.id() == containerId || packet.id() == 0xFF)) {
            closeBlockInventory(false);
            return;
        }
        if (!playerInventoryOpen) {
            if (packet.id() == lastWindowId && lastWindowId != 0) {
                sendPacket(new BedrockInventory.CloseContainer(packet.id(), packet.type(), false), true);
            }
            return;
        }
        if (packet.id() != BedrockInventory.PLAYER_INVENTORY && packet.id() != 0xFF) return;
        playerInventoryOpen = false;
        if (eventBus != null) eventBus.call(new InventoryCloseEvent(player, currentWorld,
                new BlockPosition((int) Math.floor(player.x()),
                        (int) Math.floor(player.y() - BedrockProtocol.PLAYER_POSITION_OFFSET),
                        (int) Math.floor(player.z())), "PLAYER"));
        sendPacket(new BedrockInventory.CloseContainer(BedrockInventory.PLAYER_INVENTORY,
                BedrockInventory.INVENTORY_WINDOW_TYPE, false), true);
        settleWindow(2, true);
    }

    private void handleAnimate(AnimatePacket packet) {
        if (state != State.PLAY) return;
        if (player == null || packet.actorRuntimeId() != player.entityRuntimeId()) {
            throw new IllegalArgumentException("Unexpected Animate runtime ID " + packet.actorRuntimeId());
        }
        if (playerTracker == null || !player.initialized() || !player.alive() || packet.action() != AnimatePacket.SWING) return;
        long now = System.nanoTime();
        if (lastSwingNanos != 0 && now - lastSwingNanos < TimeUnit.MILLISECONDS.toNanos(50)) return;
        lastSwingNanos = now;
        playerTracker.swing(this, new AnimatePacket(AnimatePacket.SWING, player.entityRuntimeId(),
                0, null, packet.hand()));
    }

    private void handlePlayerAction(PlayerActionPacket packet) {
        if (state == State.AWAITING_START_GAME) return;
        if (state != State.PLAY) {
            throw new IllegalArgumentException("PlayerAction received in state " + state);
        }
        if (player == null || packet.playerRuntimeId() != player.entityRuntimeId()) {
            throw new IllegalArgumentException("Unexpected PlayerAction runtime ID " + packet.playerRuntimeId());
        }

        PlayerActionType actionType = PlayerActionType.fromWireValue(packet.action());
        if (actionType == PlayerActionType.CHANGE_DIMENSION_ACK) {
            finishWorldChange();
            return;
        }
        if (pendingWorldChange != null) return;
        if (!player.alive()) {
            if (actionType == PlayerActionType.RESPAWN && currentWorld != null) moveToWorldSpawn(lastPlayerInputTick, true);
            return;
        }
        if (actionType != PlayerActionType.CREATIVE_DESTROY_BLOCK || currentWorld == null || player.gameMode() != 1) {
            return;
        }

        var removed = blockBreakProcessor.handleCreativeDestroy(player, packet.blockPosition());
        if (removed.isEmpty()) {
            var position = new BlockPosition(packet.blockPosition().x(), packet.blockPosition().y(),
                    packet.blockPosition().z());
            if (BedrockBuilding.inReach(player, position)) sendAuthoritativeBlock(position);
        } else if (eventBus != null) {
            var change = removed.orElseThrow();
            eventBus.call(new BlockBreakCompleteEvent(player, currentWorld, change.position(), change.oldState()));
        }
    }

    private void handlePlayerAuthInput(PlayerAuthInputPacket packet) {
        if (state != State.PLAY) {
            throw new IllegalArgumentException("PlayerAuthInput received in state " + state);
        }
        if (!packet.hasFiniteMovement()) {
            throw new IllegalArgumentException("PlayerAuthInput contains non-finite movement data");
        }

        if (playerAuthInputSeen && Long.compareUnsigned(packet.inputTick(), lastPlayerInputTick) <= 0) {
            return;
        }

        if (player == null || currentWorld == null) {
            throw new IllegalStateException("PlayerAuthInput arrived before player creation");
        }
        if (pendingWorldChange != null) return;
        int ticks = playerAuthInputSeen ? ticksBetween(packet.inputTick(), lastPlayerInputTick) : 1;
        lastPlayerInputTick = packet.inputTick();
        if (!playerAuthInputSeen) {
            playerAuthInputSeen = true;
            System.out.println("[Bedrock] PlayerAuthInput active for " + identity.displayName()
                    + " (inputMode=" + packet.inputMode() + ", playMode=" + packet.playMode() + ")");
        }

        if (!player.alive()) return;
        if (awaitingTeleport && !acknowledgesTeleport(packet)) return;
        if (!BedrockPlayerMovement.withinPlausibleRange(player, packet, ticks)) {
            sendMovementCorrection(packet);
            return;
        }
        if (BedrockPlayerMovement.aboveMovementLimit(currentWorld, packet.positionY())) {
            sendMovementCorrection(packet);
            return;
        }
        if (BedrockPlayerMovement.belowVoidLimit(currentWorld, packet.positionY())) {
            if (player.takesSurvivalDamage()) damagePlayer(SteorraPlayer.MAX_HEALTH, " fell out of the world.", packet.inputTick(), DamageKind.VOID, null);
            else moveToWorldSpawn(packet.inputTick(), false);
            return;
        }

        if (!movementBudget.allow(packet.positionX() - player.x(), packet.positionY() - player.y(),
                packet.positionZ() - player.z(), player.takesSurvivalDamage(), System.nanoTime())) {
            sendMovementCorrection(packet);
            return;
        }

        if (canBuild()) {
            int heldSlot = player.selectedSlot();
            var held = player.activeInventory().slots().get(heldSlot);
            blockBreakProcessor.setMiningTool(currentWorld, held.count() == 0 ? MiningTool.HAND
                    : ItemRegistry.MATERIALS.get(held.materialIndex()).miningTool(), held);
            PlayerBlockBreakProcessor.HandleResult breakResult = blockBreakProcessor.handle(player, packet);
            for (BlockPosition correction : breakResult.corrections()) sendAuthoritativeBlock(correction);
            if (player.takesSurvivalDamage()) {
                if (!breakResult.broken().isEmpty()) exertAndSync(0.005F * breakResult.broken().size());
                for (var mined : breakResult.broken()) {
                    if (!mined.harvested()) continue;
                    if (storage != null) storage.dropMinedBlock(mined.change(), held);
                    if (EnchantmentRegistry.level(held, "silk_touch") > 0) continue;
                    int experience = switch (mined.change().oldState().identifier()) {
                        case "minecraft:coal_ore", "minecraft:deepslate_coal_ore" -> 1;
                        case "minecraft:diamond_ore", "minecraft:deepslate_diamond_ore",
                                "minecraft:emerald_ore", "minecraft:deepslate_emerald_ore" -> 5;
                        case "minecraft:lapis_ore", "minecraft:deepslate_lapis_ore",
                                "minecraft:redstone_ore", "minecraft:deepslate_redstone_ore",
                                "minecraft:lit_redstone_ore", "minecraft:lit_deepslate_redstone_ore" -> 3;
                        default -> 0;
                    };
                    var pos = mined.change().position();
                    if (storage != null && experience > 0)
                        storage.dropExperience(experience, pos.x() + 0.5F, pos.y() + 0.75F, pos.z() + 0.5F);
                }
            }
            if (eventBus != null) for (var mined : breakResult.broken()) {
                var change = mined.change();
                eventBus.call(new BlockBreakCompleteEvent(player, currentWorld, change.position(), change.oldState()));
            }
            if (!held.equals(player.activeInventory().slots().get(heldSlot))) {
                sendPacket(new BedrockInventory.HotbarItem(heldSlot, BedrockBuilding.stack(player, heldSlot, blockRuntimeIds)), true);
                if (player.initialized()) publishPlayerState();
            }
        }

        Posture nextPosture = BedrockPlayerMovement.posture(currentWorld, packet, posture);
        if (BedrockPlayerMovement.blocked(player, packet, nextPosture, ticks)) {
            sendMovementCorrection(packet);
            return;
        }
        handleItemUse(packet.itemUse(), packet.yaw(), packet.pitch(), nextPosture == Posture.CROUCHING);

        int previousChunkX = player.chunkX();
        int previousChunkZ = player.chunkZ();
        float previousY = player.y();
        float dx = packet.positionX() - player.x();
        float dz = packet.positionZ() - player.z();
        boolean jumped = player.onGround() && packet.positionY() > previousY + 0.025F
                && packet.hasInputFlag(PlayerAuthInputPacket.FLAG_START_JUMPING);
        if (eventBus != null && (player.x() != packet.positionX() || player.y() != packet.positionY()
                || player.z() != packet.positionZ() || player.yaw() != packet.yaw()
                || player.pitch() != packet.pitch())) {
            var move = new PlayerMoveEvent(player, new PlayerLocation(currentWorld, player.x(), player.y(), player.z(),
                    player.yaw(), player.pitch()), new PlayerLocation(currentWorld,
                    packet.positionX(), packet.positionY(), packet.positionZ(), packet.yaw(), packet.pitch()));
            eventBus.call(move);
            if (move.isCancelled()) {
                sendMovementCorrection(packet);
                return;
            }
        }
        lastPlayerAuthInput = packet;
        boolean onGround = BedrockPlayerMovement.grounded(player, packet, nextPosture);
        posture = nextPosture;
        player.updateInput(
                packet.positionX(),
                packet.positionY(),
                packet.positionZ(),
                packet.pitch(),
                packet.yaw(),
                packet.headYaw(),
                onGround,
                packet.inputTick()
        );
        if (handleFall(previousY, onGround, packet)) return;
        descendingSince = !onGround && packet.positionY() < previousY - 0.025F
                && !packet.hasInputFlag(PlayerAuthInputPacket.FLAG_IN_CLIENT_PREDICTED_IN_VEHICLE)
                && !packet.hasInputFlag(PlayerAuthInputPacket.FLAG_HANDLED_TELEPORT) ? System.nanoTime() : 0;
        boolean sprintInput = packet.hasInputFlag(PlayerAuthInputPacket.FLAG_SPRINTING);
        if (!sprintInput) sprintReset = false;
        boolean sprinting = sprintInput && !sprintReset && posture != Posture.CROUCHING
                && (!player.takesSurvivalDamage() || player.hunger().food() > 6);
        float travelCost = posture == Posture.SWIMMING ? 0.01F : sprinting ? 0.1F : 0;
        float distance = travelCost == 0 ? 0 : (float) Math.hypot(dx, dz);
        updateHunger(distance * travelCost, jumped && posture != Posture.SWIMMING ? (sprinting ? 0.2F : 0.05F) : 0);
        if (buildingReady() && storage != null) {
            if (openContainer != null && !canUseBlockInventory(openContainer)) closeBlockInventory(true);
            collectNearbyDrops();
        }
        updatePlayerActorData(sprinting, BedrockPlayerMovement.breathing(player, posture));

        if (previousChunkX != player.chunkX() || previousChunkZ != player.chunkZ()) {
            updateChunkView(dx, dz, 0);
        } else if (player.initialized()) {
            publishPlayerState();
        }
    }

    private boolean updatePlayerActorData(boolean sprinting, boolean breathing) {
        if (breathing) {
            air = PlayerActorDataPacket.MAX_AIR;
            respirationTicks = 0;
            drowningTicks = 0;
        }
        PlayerActorDataPacket data = new PlayerActorDataPacket(
                player.entityRuntimeId(), breathing, air, player.gameMode() == 6, sprinting,
                posture == Posture.CROUCHING, posture == Posture.SWIMMING, posture.height(), player.inputTick(), false,
                eating != null || drawingBow != null, burnTicks > 0);
        PlayerActorDataPacket previous = lastActorData;
        if (previous == null || previous.breathing() != data.breathing() || previous.swimming() != data.swimming()
                || previous.crouching() != data.crouching() || previous.sprinting() != data.sprinting()
                || previous.spectator() != data.spectator() || previous.usingItem() != data.usingItem()
                || previous.burning() != data.burning()
                || Math.abs(previous.air() - air) >= 10
                || air == 0 && previous.air() != 0) {
            sendPacket(data, true);
            lastActorData = data;
            return true;
        }
        return false;
    }

    void scheduleHazardTick() {
        if (!hazardTickQueued.compareAndSet(false, true)) return;
        transport.execute(() -> {
            try {
                if (!transport.isClosed() && state == State.PLAY && player != null && player.initialized()
                        && player.alive()) tickHazards();
            } finally {
                hazardTickQueued.set(false);
            }
        });
    }

    private int portalTicks;
    private int portalDelay;
    private World portalTarget;
    private PortalLink.ReturnTrip returnTrip;
    private BlockPosition pendingLanding;
    private boolean resolvingPortal;
    private boolean mustExitPortal;

    private void tickPortal() {
        if (resolvingPortal) return;
        if (portalDelay > 0) {
            portalDelay--;
            return;
        }
        Server server = Server.getInstance();
        if (server == null || server.getWorldManager() == null || awaitingTeleport) return;
        int x = (int) Math.floor(player.x()), z = (int) Math.floor(player.z());
        int y = (int) Math.floor(player.y() - BedrockProtocol.PLAYER_POSITION_OFFSET + 0.01);
        if (y < currentWorld.settings().minY() || y > currentWorld.settings().maxY()) return;
        var block = currentWorld.blockState(x, y, z).identifier();
        World target = Portals.destination(server.getWorldManager(), currentWorld, block);
        if (target == null) mustExitPortal = false;
        if (mustExitPortal) return;
        if (portalTarget != target) {
            portalTicks = 0;
            portalTarget = target;
        }
        if (target == null || ++portalTicks < (player.gameMode() == 1 ? 1 : 40)) return;
        portalTicks = 0;
        portalDelay = 80;
        if (!block.equals("minecraft:portal") || chunkPreparation == null) {
            transferToWorld(player, target, accepted -> { });
            return;
        }
        var source = currentWorld;
        var actor = player;
        long epoch = locationEpoch;
        var origin = new BlockPosition(x, y, z);
        var previous = returnTrip;
        resolvingPortal = chunkPreparation.tryExecuteJoin(() -> {
            PortalLink link;
            try {
                link = PortalLink.resolve(target, origin, previous);
            } catch (RuntimeException failure) {
                transport.execute(() -> resolvingPortal = false);
                return;
            }
            transport.execute(() -> {
                resolvingPortal = false;
                if (!buildingReady() || player != actor || currentWorld != source || locationEpoch != epoch
                        || target.closed() || transport.isClosed() || Math.abs(player.x() - x - 0.5) > 1.5
                        || Math.abs(player.z() - z - 0.5) > 1.5
                        || Math.abs(player.y() - BedrockProtocol.PLAYER_POSITION_OFFSET - y) > 1.5
                        || !source.blockState(x, y, z).identifier().equals("minecraft:portal")) return;
                startTransfer(actor, target, link, accepted -> {
                    if (accepted) returnTrip = new PortalLink.ReturnTrip(source, origin, link.feet());
                });
            });
        });
    }

    private void tickHazards() {
        if (pendingWorldChange != null) {
            if (System.nanoTime() - pendingWorldChangeNanos > TimeUnit.SECONDS.toNanos(10))
                transport.close("Dimension transfer timed out");
            return;
        }
        flushInventoryCorrection();
        if (containerKind == ContainerKind.PLUGIN) refreshStorage();
        tickPortal();
        boolean breathing = BedrockPlayerMovement.breathing(player, posture);
        if (!breathing) {
            if (air == 0) drowningTicks++;
            else if (++respirationTicks > Math.clamp(EnchantmentRegistry.level(
                    player.survivalSlots().armor().getFirst(), "respiration"), 0, 3)) {
                respirationTicks = 0;
                air = BedrockPlayerMovement.remainingAir(air, false, 1);
            }
        }
        long tick = player.inputTick();
        if (drowningTicks >= DROWNING_DAMAGE_INTERVAL) {
            drowningTicks = 0;
            setEating(null);
            if (damagePlayer(2, " drowned.", tick)) return;
        }
        tickEffects();
        if (tickHeat(tick) || tickContact(tick)) return;
        if (updatePlayerActorData(lastActorData != null && lastActorData.sprinting(), breathing)) publishPlayerState();
    }

    private boolean tickContact(long tick) {
        if (contactCooldown > 0) contactCooldown--;
        if (contactCooldown > 0 || !player.takesSurvivalDamage()) return false;
        var hazard = PlayerCollision.contactHazard(currentWorld, player.x(),
                player.y() - BedrockProtocol.PLAYER_POSITION_OFFSET, player.z(), posture.height());
        if (hazard == ContactHazard.NONE) return false;
        boolean magma = hazard == ContactHazard.MAGMA;
        if (magma && (posture == Posture.CROUCHING || effects.containsKey(SplashPotion.FIRE_RESISTANCE)
                || EnchantmentRegistry.level(player.survivalSlots().armor().get(3), "frost_walker") > 0)) return false;
        contactCooldown = 10;
        setEating(null);
        return damagePlayer(1, magma ? " discovered the floor was lava." : " was pricked to death.",
                tick, magma ? DamageKind.FIRE : DamageKind.CONTACT, null);
    }

    private int protectedBurnDuration(int duration) {
        int best = 0;
        for (var piece : player.survivalSlots().armor())
            best = Math.max(best, EnchantmentRegistry.level(piece, "fire_protection"));
        return duration - duration * Math.min(4, best) * 15 / 100;
    }

    private boolean tickHeat(long tick) {
        if (!player.takesSurvivalDamage() || effects.containsKey(SplashPotion.FIRE_RESISTANCE)) {
            burnTicks = 0;
            heatCooldown = 0;
            return false;
        }
        if (heatCooldown > 0) heatCooldown--;
        var contact = PlayerCollision.heatContact(currentWorld, player.x(),
                player.y() - BedrockProtocol.PLAYER_POSITION_OFFSET, player.z(), posture.height());
        burnTicks = switch (contact) {
            case WATER -> 0;
            case LAVA -> protectedBurnDuration(LAVA_BURN_DURATION);
            case FIRE -> Math.max(burnTicks, protectedBurnDuration(FIRE_BURN_DURATION));
            case NONE -> Math.max(0, burnTicks - 1);
        };
        if (burnTicks == 0 || heatCooldown > 0) return false;
        boolean lava = contact == HeatContact.LAVA;
        heatCooldown = lava ? LAVA_DAMAGE_INTERVAL : BURN_DAMAGE_INTERVAL;
        setEating(null);
        return damagePlayer(lava ? 4 : 1, lava ? " tried to swim in lava."
                : contact == HeatContact.FIRE ? " went up in flames." : " burned to death.", tick,
                lava || contact == HeatContact.FIRE ? DamageKind.FIRE : DamageKind.BURN, null);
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
        var server = Server.getInstance();
        if (server != null) sendAvailableCommands(server.getCommandManager());
        if (blockRuntimeIds != null) sendBuildingInventory(true);
        refreshStorage();
        if (playerTracker != null) playerTracker.join(this, playerSnapshot());
        if (eventBus != null) eventBus.call(new PlayerJoinEvent(player));
        refreshMobView();
        System.out.println("[Bedrock] Local player initialized: " + identity.displayName());
    }

    private void publishPlayerState() {
        if (playerTracker != null) playerTracker.update(this, playerSnapshot());
    }

    private BedrockPlayerTracker.Snapshot playerSnapshot() {
        int selected = player.selectedSlot();
        var heldItem = BedrockBuilding.stack(player, selected, blockRuntimeIds);
        return BedrockPlayerTracker.Snapshot.capture(player, lastActorData, heldItem, selected,
                armorEquipment(), descendingSince, effectLevel(SplashPotion.STRENGTH), effectLevel(SplashPotion.WEAKNESS));
    }

    private boolean buildingReady() {
        return !disconnecting && state == State.PLAY && player != null && player.initialized() && player.alive()
                && pendingWorldChange == null && currentWorld == player.world() && blockRuntimeIds != null;
    }

    private void handleHotbarSelection(int slot, int container) {
        if (!buildingReady() || !canUseInventory() || container != BedrockInventory.PLAYER_INVENTORY) return;
        if (!BuildingHotbar.validSlot(slot)) {
            sendBuildingInventory(true);
            return;
        }
        if (eventBus != null && slot != player.selectedSlot()) {
            var event = new PlayerHotbarChangeEvent(player, player.selectedSlot(), slot);
            eventBus.call(event);
            if (event.isCancelled()) {
                sendHotbarSelection();
                return;
            }
        }
        if (playerTracker != null && slot != player.selectedSlot()) playerTracker.clearHook(this);
        player.selectHotbarSlot(slot);
        if (eating != null && eating.slot() != slot) setEating(null);
        if (drawingBow != null && drawingBow.slot() != slot) setDrawingBow(null);
        publishPlayerState();
    }

    void sendInventoryBootstrap() {
        sendPacket(new BedrockInventory.CreativeContent(BedrockItems.catalogue(player.world(), blockRuntimeIds)), true);
        sendBuildingInventory(false);
        sendArmorInventory();
        var uiSlots = new ArrayList<>(java.util.Collections.nCopies(54, BedrockInventory.ItemStack.EMPTY));
        uiSlots.set(BedrockInventory.CURSOR_SLOT, BedrockBuilding.stack(player.world(), player.activeInventory().cursor(), blockRuntimeIds));
        sendPacket(new BedrockInventory.Content(BedrockInventory.UI_WINDOW, BedrockInventory.CURSOR_CONTAINER, uiSlots), true);
        sendPacket(new BedrockInventory.Content(BedrockInventory.OFFHAND_WINDOW, BedrockInventory.OFFHAND_CONTAINER,
                List.of(BedrockInventory.ItemStack.EMPTY)), true);
        sendHotbarSelection();
        sendBatch(BedrockItems.craftingBatch(player.world(), blockRuntimeIds));
        sendPacket(new BedrockInventory.ScreenOptions(), true);
    }

    private void sendArmorInventory() {
        var items = new ArrayList<>(armorEquipment().items());
        items.add(BedrockInventory.ItemStack.EMPTY);
        sendPacket(new BedrockInventory.Content(BedrockInventory.ARMOR_WINDOW, BedrockInventory.ARMOR_CONTAINER,
                items), true);
    }

    private BedrockInventory.ArmorEquipment armorEquipment() {
        var armor = player.survivalSlots().armor();
        return new BedrockInventory.ArmorEquipment(player.entityRuntimeId(), armor.stream()
                .map(stack -> BedrockBuilding.stack(player.world(), stack, blockRuntimeIds)).toList());
    }

    private int craftingGridWidth() {
        if (!player.takesSurvivalDamage()) return 0;
        if (containerKind == ContainerKind.TABLE) return 3;
        return playerInventoryOpen ? 2 : 0;
    }

    private void sendCraftingGrid() {
        int width = craftingGridWidth();
        if (width == 0) return;
        var owned = player.survivalSlots();
        var grid = width == 2 ? owned.handGrid() : owned.tableGrid();
        int first = width == 2 ? BedrockInventory.HAND_GRID : BedrockInventory.TABLE_GRID;
        for (int slot = 0; slot < grid.size(); slot++) {
            sendPacket(new BedrockInventory.UiItem(first + slot,
                    BedrockBuilding.stack(currentWorld, grid.get(slot), blockRuntimeIds)), true);
        }
    }

    private void settleWindow(int width, boolean syncClient) {
        List<BuildingInventory.Stack> overflow;
        final var actor = player;
        final var destination = storage;
        if (actor == null) return;
        synchronized (actor) {
            if (actor != player || destination != storage || actor.closed()) return;
            var snapshot = actor.inventory();
            var result = snapshot.closeWindow(width, syncClient && actor.alive() && destination != null && !currentWorld.closed());
            var next = result.inventory();
            if (next == snapshot || !actor.commitInventory(snapshot, actor.gameMode(),
                    next.contents(), next.equipment())) return;
            overflow = result.overflow();
        }
        if (destination != null) {
            for (var stack : overflow) {
                destination.drop(stack, actor.x(), actor.y() - BedrockProtocol.PLAYER_POSITION_OFFSET + 0.15F, actor.z());
            }
        }
        if (syncClient && actor == player) {
            sendBuildingInventory(false);
            sendCursor(actor.activeInventory());
            publishPlayerState();
        }
    }

    private void sendBuildingInventory(boolean select) {
        var inventory = player.activeInventory();
        var items = new ArrayList<BedrockInventory.ItemStack>(BedrockInventory.PLAYER_INVENTORY_SIZE);
        for (var stack : inventory.slots()) {
            items.add(BedrockBuilding.stack(player.world(), stack, blockRuntimeIds));
        }
        sendPacket(new BedrockInventory.Content(items), true);
        if (select) sendHotbarSelection();
    }

    private void confirmInventoryChanges(BuildingInventory before, InventoryTransaction.Result next) {
        var after = next.inventory();
        if (next.crafted() != null) {
            sendBuildingInventory(false);
            sendCursor(after);
        } else {
            int changes = 0;
            for (int i = 0; i < after.slots().size(); i++) {
                if (!after.slots().get(i).equals(before.slots().get(i))) changes++;
            }
            if (changes > 4) sendBuildingInventory(false);
            else if (changes > 0) {
                for (int i = 0; i < after.slots().size(); i++) {
                    var stack = after.slots().get(i);
                    if (!stack.equals(before.slots().get(i))) {
                        sendPacket(new BedrockInventory.HotbarItem(i,
                                BedrockBuilding.stack(currentWorld, stack, blockRuntimeIds)), true);
                    }
                }
            }
            if (!after.cursor().equals(before.cursor())) sendCursor(after);
        }
    }

    private void sendHotbarSelection() {
        sendPacket(new BedrockInventory.Selection(
                player.selectedSlot(), BedrockInventory.PLAYER_INVENTORY, true), true);
    }

    private void handleInventoryChanges(BedrockInventory.Transaction transaction) {
        if (!canUseInventory()) return;
        if (openContainer != null && !canUseBlockInventory(openContainer)) {
            closeBlockInventory(true);
            resyncInventory();
            return;
        }
        if (eating != null && !transaction.actions().isEmpty()) setEating(null);
        if (drawingBow != null && !transaction.actions().isEmpty()) setDrawingBow(null);
        var custom = pluginScreen instanceof PluginScreen.Chest chest ? chest.inventory() : null;
        if (custom != null && custom.readOnly()) {
            int choice = -1;
            for (var action : transaction.actions()) {
                int slot = action.slot();
                if (action.source() != BedrockInventory.Action.CONTAINER || action.container() == null
                        || action.container() != containerId || slot < 0 || slot >= custom.contents().size()) continue;
                var icon = custom.contents().get(slot);
                if (icon.count() > 0 && icon.equals(BedrockItems.resolve(currentWorld, action.before(), blockRuntimeIds))) {
                    choice = slot;
                    break;
                }
            }
            if (choice >= 0) closeBlockInventory(true, choice);
            resyncInventory();
            return;
        }
        synchronized (custom != null ? custom : storage == null ? player : storage) {
            int mode = player.gameMode();
            var snapshot = player.inventory();
            var current = snapshot.contents();
            var owned = snapshot.equipment();
            var window = blockInventoryContents();
            var container = openContainer;
            int windowId = containerId;
            int gridWidth = craftingGridWidth();
            boolean catalogue = mode == 1 && container == null && transaction.actions().stream()
                    .noneMatch(action -> action.source() == BedrockInventory.Action.WORLD);
            var next = InventoryTransaction.apply(currentWorld, current, owned, gridWidth,
                    window.isEmpty() ? -1 : containerId, window, containerKind == ContainerKind.FURNACE,
                    catalogue, transaction.actions(), blockRuntimeIds);
            if (next != null && (storage != null || next.drops().isEmpty())
                    && allowInventoryTransaction(transaction, current, owned, next)
                    && buildingReady() && canUseInventory() && windowId == containerId && gridWidth == craftingGridWidth()
                    && java.util.Objects.equals(container, openContainer)
                    && (container == null || canUseBlockInventory(container)) && window.equals(blockInventoryContents())
                    && (containerKind == ContainerKind.ENDER_CHEST
                        ? player.commitEnderChest(snapshot, mode, next.inventory(), next.owned(), window, next.window())
                        : player.commitInventory(snapshot, mode, next.inventory(), next.owned()))) {
                boolean windowChanged = !window.equals(next.window());
                if (windowChanged && custom != null) {
                    custom.replace(next.window());
                    refreshStorage();
                }
                if (windowChanged && containerKind == ContainerKind.CHEST) {
                    if (openPair == null) storage.setContents(openContainer, next.window());
                    else storage.setPairedContents(openPair, next.window());
                }
                if (windowChanged && containerKind == ContainerKind.ENDER_CHEST) refreshStorage();
                if (windowChanged && containerKind == ContainerKind.HOPPER) storage.setHopper(openContainer, next.window());
                if (windowChanged && containerKind == ContainerKind.FURNACE) {
                    int smelted = storage.updateFurnace(openContainer, next.window());
                    if (smelted > 0 && player.takesSurvivalDamage()) dropExperienceAtPlayer(smelted);
                }
                if (!next.owned().armor().equals(owned.armor())) {
                    sendArmorInventory();
                    sendPacket(armorEquipment(), true);
                }
                confirmInventoryChanges(current, next);
                if (gridWidth != 0 && (next.crafted() != null || !owned.equals(next.owned()))) sendCraftingGrid();
                double angle = Math.toRadians(player.yaw());
                for (var drop : next.drops()) {
                    storage.drop(drop, player.x() - (float) Math.sin(angle) * 1.35F,
                            player.y() - BedrockProtocol.PLAYER_POSITION_OFFSET + 0.15F,
                            player.z() + (float) Math.cos(angle) * 1.35F);
                }
                publishPlayerState();
                return;
            }
        }
        resyncInventory();
    }

    private void flushInventoryCorrection() {
        if (inventoryCorrectionPending && inventoryCorrections.take(1, System.nanoTime())) resyncInventory();
    }

    private void resyncInventory() {
        if (!buildingReady()) return;
        inventoryCorrectionPending = false;
        sendBuildingInventory(false);
        sendCursor(player.activeInventory());
        sendArmorInventory();
        sendCraftingGrid();
        if (openContainer != null) {
            sentBlockContents = null;
            refreshStorage();
        }
    }

    private boolean allowInventoryTransaction(BedrockInventory.Transaction transaction,
                                               BuildingInventory before, SurvivalSlots oldSlots,
                                               InventoryTransaction.Result next) {
        if (eventBus == null) return true;
        var after = next.inventory();
        var newSlots = next.owned();
        var drops = next.drops();
        var change = new InventoryTransactionEvent(player, before, after);
        eventBus.call(change);
        if (change.isCancelled()) return false;
        for (int slot = 0; slot < SurvivalSlots.ARMOR_SIZE; slot++) {
            var oldArmor = oldSlots.armor().get(slot);
            var newArmor = newSlots.armor().get(slot);
            if (oldArmor.equals(newArmor)) continue;
            var event = new PlayerArmorChangeEvent(player, slot, oldArmor, newArmor);
            eventBus.call(event);
            if (event.isCancelled()) return false;
        }
        for (var drop : drops) {
            var event = new PlayerItemDropEvent(player, drop);
            eventBus.call(event);
            if (event.isCancelled()) return false;
        }
        var actions = transaction.actions();
        var recipe = next.crafted();
        if (recipe != null) {
            var event = new ItemCraftEvent(player, recipe.name(), recipe.output());
            eventBus.call(event);
            if (event.isCancelled()) return false;
        }
        for (var source : actions) {
            if (source.source() != BedrockInventory.Action.CONTAINER || source.container() == null
                    || source.container() != BedrockInventory.PLAYER_INVENTORY
                    || source.before().count() <= source.after().count()) continue;
            for (var destination : actions) {
                if (destination == source || destination.source() != BedrockInventory.Action.CONTAINER
                        || destination.container() == null
                        || destination.container() != BedrockInventory.PLAYER_INVENTORY
                        || destination.after().count() <= destination.before().count()
                        || source.before().itemId() != destination.after().itemId()
                        || source.before().metadata() != destination.after().metadata()
                        || source.before().damage() != destination.after().damage()
                        || !source.before().itemData().equals(destination.after().itemData())) continue;
                var item = BedrockItems.resolve(currentWorld, source.before(), blockRuntimeIds);
                if (item != null && item.count() > 0) {
                    var event = new InventoryMoveItemEvent(player, source.slot(), destination.slot(),
                            item.withCount(source.before().count() - source.after().count()));
                    eventBus.call(event);
                    if (event.isCancelled()) return false;
                }
                break;
            }
            break;
        }
        return true;
    }

    private boolean canBuild() {
        int mode = player.gameMode();
        return mode == 0 || mode == 1 || mode == 5;
    }

    private boolean canUseInventory() {
        return pendingWorldChange == null && (canBuild() || player.gameMode() == 2);
    }

    private void sendCursor(BuildingInventory inventory) {
        sendPacket(new BedrockInventory.CursorItem(BedrockBuilding.stack(currentWorld, inventory.cursor(), blockRuntimeIds)), true);
    }

    private record WorkstationMenu(int id, long epoch, BlockPosition position, String block,
                                   PlayerInventory inventory, int shelves, List<WorkstationOffer> offers, boolean renaming) {}

    private void openWorkstation(BlockPosition position, String block) {
        if (playerInventoryOpen || openContainer != null || awaitingTeleport) return;
        workstation = null;
        boolean table = block.equals(EquipmentWorkstation.TABLE);
        boolean brewing = block.equals(Brewing.STAND);
        var inventory = player.inventory();
        int shelves = table ? EquipmentWorkstation.bookshelves(currentWorld, position) : 0;
        var offers = brewing ? Brewing.offers(inventory) : EquipmentWorkstation.offers(block, inventory, shelves);
        boolean rename = EquipmentWorkstation.isAnvil(block) && EquipmentWorkstation.canRename(inventory);
        if (offers.isEmpty() && !rename) {
            commandSender.sendMessage(brewing ? "Hold a water bottle or potion. Bring blaze powder and a brewing ingredient."
                    : table ? "Hold one book or unenchanted gear and bring lapis lazuli."
                    : "Hold an item to rename it, or bring repair materials, matching gear or an enchanted book.");
            return;
        }
        setEating(null);
        setDrawingBow(null);
        int id = ++nextFormId;
        workstation = new WorkstationMenu(id, locationEpoch, position, block, inventory, shelves, offers, false);
        String title = brewing ? "Brewing Stand" : table ? "Enchanting Table" : "Anvil";
        String content = brewing ? "Each batch uses 1 blaze powder plus the listed ingredient. Up to 3 matching bottles."
                : "Your level is " + player.experience().level()
                + (table ? ". Bookshelves " + shelves + "/15. More tiers at 5 and 15." : ". Combining consumes the second item.");
        var buttons = new java.util.StringJoiner(",");
        for (var offer : offers) {
            String cost = brewing ? "" : " / " + offer.levels() + (offer.levels() == 1 ? " level" : " levels");
            buttons.add("{\"text\":\"" + offer.label() + cost + "\"}");
        }
        if (rename) buttons.add("{\"text\":\"Rename item / 1 level\"}");
        sendPacket(new BedrockForms.Request(id, "{\"type\":\"form\",\"title\":\"" + title
                + "\",\"content\":\"" + content + "\",\"buttons\":[" + buttons + "]}"), true);
    }

    private boolean validWorkstation(WorkstationMenu menu) {
        if (!buildingReady() || !player.takesSurvivalDamage() || menu.epoch() != locationEpoch || awaitingTeleport
                || playerInventoryOpen || openContainer != null || player.inventory() != menu.inventory()
                || !BedrockBuilding.inReach(player, menu.position())) return false;
        if (!BlockAttachments.state(currentWorld, menu.position()).identifier().equals(menu.block())) return false;
        return !menu.block().equals(EquipmentWorkstation.TABLE)
                || menu.shelves() == EquipmentWorkstation.bookshelves(currentWorld, menu.position());
    }

    private void openSign(BlockPosition pos) {
        if (storage == null || !canBuild() || !player.alive()) return;
        var text = storage.sign(pos);
        if (text == null) return;
        signEditor = new SignEditor(++nextFormId, currentWorld, pos, text);
        sendPacket(signEditor.request(), true);
    }

    private void handleSignEdit(BedrockForms.Response response) {
        var editor = signEditor;
        signEditor = null;
        var text = SignEditor.parse(response.value());
        var pos = editor.position();
        if (text == null || storage == null || currentWorld != editor.world() || !canBuild()
                || !player.alive() || !isWatching(pos) || !BedrockBuilding.inReach(player, pos)
                || storage.sign(pos) != editor.original()
                || !BlockAttachments.sign(BlockAttachments.state(currentWorld, pos).identifier())) return;
        if (eventBus != null) {
            var event = new com.jaiden.steorra.api.event.PlayerSignEditEvent(player, currentWorld, pos,
                    editor.original().text(), text.text());
            eventBus.call(event);
            if (event.isCancelled()) return;
        }
        if (currentWorld != editor.world() || player.world() != currentWorld || !canBuild()
                || !BedrockBuilding.inReach(player, pos) || !storage.editSign(pos, editor.original(), text)) return;
        if (playerTracker != null) playerTracker.signChanged(currentWorld, pos);
        else sendSign(pos);
    }

    void scheduleSignUpdate(World world, BlockPosition pos) {
        transport.execute(() -> {
            if (!transport.isClosed() && currentWorld == world && isWatching(pos)) sendSign(pos);
        });
    }

    private void sendSign(BlockPosition pos) {
        var text = storage.sign(pos);
        if (text != null) sendPacket(new BedrockInventory.SignData(networkPosition(pos), text.text()), true);
    }

    private void handleWorkstation(BedrockForms.Response response) {
        var menu = workstation;
        if (menu == null || menu.id() != response.id()) return;
        workstation = null;
        if (response.value() == null || !validWorkstation(menu)) return;
        WorkstationOffer offer;
        if (menu.renaming()) {
            offer = EquipmentWorkstation.rename(menu.inventory(), BedrockForms.singleInput(response.value()));
            if (offer == null) return;
        } else {
            int choice;
            try {
                choice = Integer.parseInt(response.value().trim());
            } catch (NumberFormatException ignored) {
                return;
            }
            if (choice == menu.offers().size() && EquipmentWorkstation.isAnvil(menu.block())
                    && EquipmentWorkstation.canRename(menu.inventory())) {
                int id = ++nextFormId;
                workstation = new WorkstationMenu(id, menu.epoch(), menu.position(), menu.block(), menu.inventory(),
                        menu.shelves(), menu.offers(), true);
                sendPacket(BedrockForms.rename(id, menu.inventory().held().metadata().name()), true);
                return;
            }
            if (choice < 0 || choice >= menu.offers().size()) return;
            offer = menu.offers().get(choice);
        }
        if (player.experience().level() < offer.levels()) {
            commandSender.sendMessage("You need " + offer.levels() + " experience levels.");
            return;
        }
        if (eventBus != null) {
            var event = new InventoryTransactionEvent(player, menu.inventory().contents(), offer.result());
            eventBus.call(event);
            if (event.isCancelled() || !validWorkstation(menu)) return;
        }
        if (!player.commitWorkstation(menu.inventory(), offer.result(), offer.levels())) return;
        if (EquipmentWorkstation.isAnvil(menu.block()) && java.util.concurrent.ThreadLocalRandom.current().nextInt(100) < 12)
            EquipmentWorkstation.wearAnvil(currentWorld, menu.position(), menu.block());
        sendBuildingInventory(false);
        sendExperience(player.inputTick());
        publishPlayerState();
        commandSender.sendMessage("Applied " + offer.label() + ".");
    }

    void show(SteorraPlayer actor, PluginScreen screen, CompletableFuture<OptionalInt> result) {
        transport.execute(() -> {
            if (result.isDone()) return;
            if (actor != player || !buildingReady() || transport.isClosed() || pluginScreen != null
                    || playerInventoryOpen || openContainer != null || signEditor != null || workstation != null) {
                result.complete(OptionalInt.empty());
                return;
            }
            pluginScreen = screen;
            screenResult = result;
            result.whenComplete((value, error) -> {
                if (result.isCancelled()) transport.execute(() -> {
                    if (screenResult != result) return;
                    if (containerKind == ContainerKind.PLUGIN) closeBlockInventory(true);
                    else finishScreen(-1);
                });
            });
            if (screen instanceof PluginScreen.Form form) {
                pluginFormId = ++nextFormId;
                sendPacket(BedrockForms.buttons(pluginFormId, form), true);
            } else if (screen instanceof PluginScreen.Chest chest) {
                if (storage != null && canUseInventory() && BedrockBuilding.inReach(player, chest.anchor())
                        && BlockAttachments.CHEST.equals(BlockAttachments.state(currentWorld, chest.anchor()).identifier())
                        && ChestPair.find(currentWorld, chest.anchor()) == null)
                    openBlockInventory(chest.anchor(), ContainerKind.PLUGIN);
                if (containerKind != ContainerKind.PLUGIN) finishScreen(-1);
            }
        });
    }

    private void finishScreen(int index) {
        var result = screenResult;
        var screen = pluginScreen;
        pluginScreen = null;
        screenResult = null;
        if (result == null || result.isDone()) return;
        if (!buildingReady()) index = -1;
        if (index >= 0 && eventBus != null) {
            var event = new PlayerScreenSelectEvent(player, screen, index);
            eventBus.call(event);
            if (event.isCancelled()) index = -1;
        }
        result.complete(index < 0 ? OptionalInt.empty() : OptionalInt.of(index));
    }

    private void openBlockInventory(BlockPosition position, ContainerKind kind) {
        if (playerInventoryOpen || openContainer != null || !BedrockBuilding.inReach(player, position)
                || kind != ContainerKind.TABLE && storage == null) return;
        var pair = kind == ContainerKind.CHEST ? ChestPair.find(currentWorld, position) : null;
        if (pair != null) {
            var partner = pair.other(position);
            if (!allowInteract(partner, BlockAttachments.state(currentWorld, partner))) return;
        }
        if (eventBus != null) {
            var event = new InventoryOpenEvent(player, currentWorld, position, kind.name());
            eventBus.call(event);
            if (event.isCancelled()) return;
        }
        setEating(null);
        containerId = allocateWindowId();
        openContainer = position;
        openPair = pair;
        containerKind = kind;
        sentBlockContents = null;
        sentFurnace = null;
        if (kind == ContainerKind.CHEST || kind == ContainerKind.ENDER_CHEST || kind == ContainerKind.PLUGIN) {
            sendChestData(position);
            if (pair != null) sendChestData(pair.other(position));
        }
        if (kind == ContainerKind.HOPPER) sendPacket(new BedrockInventory.HopperData(networkPosition(position)), true);
        if (kind == ContainerKind.FURNACE) sendPacket(new BedrockInventory.FurnaceData(networkPosition(position)), true);
        sendPacket(new BedrockInventory.OpenPlayerInventory(networkPosition(position), containerId, kind.type), true);
        sendCursor(player.activeInventory());
        if (kind == ContainerKind.TABLE) sendCraftingGrid();
        refreshStorage();
    }

    private int allocateWindowId() {
        lastWindowId = lastWindowId % 99 + 1;
        return lastWindowId;
    }

    private void closeBlockInventory(boolean initiatedByServer) {
        closeBlockInventory(initiatedByServer, -1);
    }

    private void closeBlockInventory(boolean initiatedByServer, int selection) {
        boolean custom = containerKind == ContainerKind.PLUGIN;
        if (eventBus != null) eventBus.call(new InventoryCloseEvent(player, currentWorld,
                openContainer, containerKind.name()));
        sendPacket(new BedrockInventory.CloseContainer(containerId, containerKind.type, initiatedByServer), true);
        int width = containerKind == ContainerKind.TABLE ? 3 : 0;
        openContainer = null;
        openPair = null;
        containerKind = null;
        sentBlockContents = null;
        sentFurnace = null;
        settleWindow(width, true);
        if (custom) finishScreen(selection);
    }

    private boolean canUseBlockInventory(BlockPosition position) {
        if (!BedrockBuilding.inReach(player, position)) return false;
        String id = BlockAttachments.state(currentWorld, position).identifier();
        if (containerKind == ContainerKind.CHEST || containerKind == ContainerKind.PLUGIN)
            return BlockAttachments.CHEST.equals(id) && java.util.Objects.equals(openPair, ChestPair.find(currentWorld, position));
        return containerKind == ContainerKind.FURNACE ? FurnaceState.isFurnace(id) : id.equals(containerKind.block);
    }

    private List<BuildingInventory.Stack> blockInventoryContents() {
        if (containerKind == ContainerKind.PLUGIN) return ((PluginScreen.Chest) pluginScreen).inventory().contents();
        if (containerKind == ContainerKind.ENDER_CHEST) return player.enderChest();
        if (containerKind == ContainerKind.CHEST)
            return openPair == null ? storage.contents(openContainer) : storage.pairedContents(openPair);
        if (containerKind == ContainerKind.HOPPER) return storage.hopper(openContainer);
        if (containerKind == ContainerKind.FURNACE) return storage.furnace(openContainer).slots();
        return List.of();
    }

    private enum ContainerKind {
        PLUGIN(0, BlockAttachments.CHEST),
        CHEST(0, BlockAttachments.CHEST), ENDER_CHEST(0, BlockAttachments.ENDER_CHEST), TABLE(1, CraftingRecipe.TABLE_BLOCK), FURNACE(2, CraftingRecipe.FURNACE_BLOCK), HOPPER(8, HopperTransfers.BLOCK);
        private final int type;
        private final String block;
        ContainerKind(int type, String block) {
            this.type = type;
            this.block = block;
        }
    }

    private void sendChestData(BlockPosition position) {
        String id = BlockAttachments.state(currentWorld, position).identifier();
        boolean ender = BlockAttachments.ENDER_CHEST.equals(id);
        if (!ender && !BlockAttachments.CHEST.equals(id)) return;
        var pair = ender ? null : ChestPair.find(currentWorld, position);
        sendPacket(new BedrockInventory.ChestData(networkPosition(position),
                pair == null ? null : networkPosition(pair.other(position)),
                pair != null && pair.first().equals(position), ender), true);
    }

    private static BedrockBinary.BlockPosition networkPosition(BlockPosition position) {
        return new BedrockBinary.BlockPosition(position.x(), position.y(), position.z());
    }

    private void scheduleStorageRefresh() {
        if (!storageRefreshQueued.compareAndSet(false, true)) return;
        transport.execute(() -> {
            storageRefreshQueued.set(false);
            refreshStorage();
        });
    }

    private void refreshStorage() {
        if (storage == null || !buildingReady()) return;
        if (openContainer != null) {
            if (!canUseBlockInventory(openContainer)) closeBlockInventory(true);
            else if (containerKind != ContainerKind.TABLE) {
                var contents = blockInventoryContents();
                if (!contents.equals(sentBlockContents)) {
                    sendPacket(new BedrockInventory.Content(containerId, BedrockInventory.LEVEL_ENTITY_CONTAINER,
                            contents.stream().map(stack -> BedrockBuilding.stack(currentWorld, stack, blockRuntimeIds))
                                    .toList()), true);
                    sentBlockContents = contents;
                }
                if (containerKind == ContainerKind.FURNACE) {
                    var current = storage.furnace(openContainer);
                    if (sentFurnace == null || sentFurnace.progress() != current.progress())
                        sendPacket(new BedrockInventory.FurnaceProperty(containerId, 0, current.progress()), true);
                    if (sentFurnace == null || sentFurnace.fuelLeft() != current.fuelLeft())
                        sendPacket(new BedrockInventory.FurnaceProperty(containerId, 1, current.fuelLeft()), true);
                    if (sentFurnace == null || sentFurnace.fuelDuration() != current.fuelDuration())
                        sendPacket(new BedrockInventory.FurnaceProperty(containerId, 2, current.fuelDuration()), true);
                    sentFurnace = current;
                }
            }
        }
        refreshOrbs();
        var next = new HashMap<Long, BuildingStorage.Drop>();
        for (var drop : storage.drops()) {
            if (isWatching(new BlockPosition((int) Math.floor(drop.x()), (int) Math.floor(drop.y()),
                    (int) Math.floor(drop.z())))) next.put(drop.id(), drop);
        }
        for (var entry : visibleDrops.entrySet()) {
            var current = next.get(entry.getKey());
            if (current == null || !current.stack().equals(entry.getValue().stack()))
                sendPacket(new RemoveActorPacket(entry.getKey()), true);
        }
        for (var drop : next.values()) {
            var previous = visibleDrops.get(drop.id());
            if (previous == null || !previous.stack().equals(drop.stack())) {
                sendPacket(new BedrockInventory.AddItem(drop.id(), BedrockBuilding.stack(currentWorld, drop.stack(),
                        blockRuntimeIds), drop.x(), drop.y(), drop.z()), true);
            } else if (!drop.equals(previous)) {
                sendPacket(new MoveActorAbsolutePacket(drop.id(), drop.x(), drop.y(), drop.z(), 0,
                        drop.velocityY() == 0), true);
            }
        }
        visibleDrops.clear();
        visibleDrops.putAll(next);
        var nextTnt = new HashMap<Long, BuildingStorage.PrimedTnt>();
        for (var tnt : storage.primedTnt()) {
            if (isWatching(new BlockPosition((int) Math.floor(tnt.x()), (int) Math.floor(tnt.y()),
                    (int) Math.floor(tnt.z())))) nextTnt.put(tnt.id(), tnt);
        }
        for (long id : visibleTnt.keySet()) {
            if (!nextTnt.containsKey(id)) sendPacket(new RemoveActorPacket(id), true);
        }
        for (var tnt : nextTnt.values()) {
            if (!visibleTnt.containsKey(tnt.id())) sendPacket(new AddActorPacket(tnt.id(), "minecraft:tnt",
                    tnt.x(), tnt.y(), tnt.z(), 0, 0.98F, 0.98F, 1, 1, false, false), true);
        }
        visibleTnt.clear();
        visibleTnt.putAll(nextTnt);
    }

    private void refreshOrbs() {
        if (visibleOrbs.isEmpty() && !storage.hasExperience()) return;
        var next = new HashMap<Long, ExperienceOrb>();
        for (var orb : storage.experienceOrbs()) {
            if (!isWatching(new BlockPosition((int) Math.floor(orb.x()), (int) Math.floor(orb.y()),
                    (int) Math.floor(orb.z())))) continue;
            next.put(orb.id(), orb);
            var old = visibleOrbs.get(orb.id());
            if (old == null) {
                sendPacket(new AddActorPacket(orb.id(), "minecraft:xp_orb", orb.x(), orb.y(), orb.z(),
                        0, 0.25F, 0.25F, 1, 1, false, false), true);
            } else if (old.x() != orb.x() || old.y() != orb.y() || old.z() != orb.z()) {
                sendPacket(new MoveActorAbsolutePacket(orb.id(), orb.x(), orb.y(), orb.z(), 0, false), true);
            }
        }
        for (long id : visibleOrbs.keySet()) {
            if (!next.containsKey(id)) sendPacket(new RemoveActorPacket(id), true);
        }
        visibleOrbs.clear();
        visibleOrbs.putAll(next);
    }

    private void dropExperienceAtPlayer(int points) {
        storage.dropExperience(points, player.x(), player.y() - BedrockProtocol.PLAYER_POSITION_OFFSET + 0.4F, player.z());
    }

    void scheduleMobExperience(com.jaiden.steorra.core.gameplay.MobManager.Mob mob) {
        transport.execute(() -> {
            if (storage != null && currentWorld == mob.world() && player != null && player.takesSurvivalDamage())
                storage.dropMobExperience(mob);
        });
    }

    void scheduleExperienceSync(SteorraPlayer collector) {
        transport.execute(() -> {
            if (!transport.isClosed() && player == collector && state == State.PLAY) sendExperience(player.inputTick());
        });
    }

    private void collectNearbyDrops() {
        if (!canUseInventory()) return;
        boolean pickedUp = false;
        final var source = storage;
        final var collector = player;
        if (source == null || collector == null) return;
        synchronized (source) {
            long now = System.currentTimeMillis();
            for (var drop : source.drops()) {
                if (storage != source || player != collector) break;
                if (!source.available(drop, now)) continue;
                float x = drop.x() - collector.x();
                float y = drop.y() - (collector.y() - BedrockProtocol.PLAYER_POSITION_OFFSET);
                float z = drop.z() - collector.z();
                if (x * x + y * y + z * z > 1.0F) continue;
                int mode = collector.gameMode();
                var snapshot = collector.inventory();
                var insertion = snapshot.contents().insert(drop.stack());
                if (insertion.remainder().equals(drop.stack())) continue;
                if (eventBus != null) {
                    var pickedStack = drop.stack().withCount(drop.stack().count() - insertion.remainder().count());
                    var pickup = new PlayerItemPickupEvent(collector, drop.id(), pickedStack);
                    eventBus.call(pickup);
                    if (pickup.isCancelled()) continue;
                    var inventoryPickup = new InventoryPickupEvent(collector, drop.id(), pickedStack);
                    eventBus.call(inventoryPickup);
                    if (inventoryPickup.isCancelled()) continue;
                }

                if (storage != source || player != collector
                        || !source.available(drop, System.currentTimeMillis()) || !buildingReady()
                        || !collector.commitInventory(snapshot, mode, insertion.inventory(), snapshot.equipment())) continue;
                source.collect(drop, insertion.remainder());
                if (insertion.remainder().count() == 0 && visibleDrops.containsKey(drop.id())) {
                    sendPacket(new BedrockInventory.TakeItem(drop.id(), collector.entityRuntimeId()), true);
                }
                pickedUp = true;
            }
        }
        if (pickedUp) sendBuildingInventory(false);
    }

    private boolean allowBreak(SteorraPlayer actor, BlockPosition position,
                               com.jaiden.steorra.api.block.BlockState state,
                               PlayerBlockBreakEvent.Cause cause) {
        if (!actor.world().rules().contains(position.x(), position.z())) return false;
        if (eventBus == null) return true;
        var event = new PlayerBlockBreakEvent(actor, actor.world(), position, state, cause);
        eventBus.call(event);
        return !event.isCancelled();
    }

    private boolean allowPlace(List<PlayerBlockPlaceEvent.Edit> edits, PlayerBlockPlaceEvent.Cause cause) {
        for (var edit : edits)
            if (!currentWorld.rules().contains(edit.position().x(), edit.position().z())) return false;
        if (eventBus == null) return true;
        var event = new PlayerBlockPlaceEvent(player, currentWorld, edits, cause);
        eventBus.call(event);
        return !event.isCancelled();
    }

    private boolean allowPlacement(BedrockBuilding.Placement placement) {
        var edits = new java.util.ArrayList<PlayerBlockPlaceEvent.Edit>();
        edits.add(new PlayerBlockPlaceEvent.Edit(placement.position(), placement.expected(),
                placement.replacement()));
        if (placement.upperReplacement() != null) {
            edits.add(new PlayerBlockPlaceEvent.Edit(BlockAttachments.above(placement.position()),
                    placement.upperExpected(), placement.upperReplacement()));
        }
        return allowPlace(edits, PlayerBlockPlaceEvent.Cause.ITEM);
    }

    private void completePlacement(List<PlayerBlockPlaceEvent.Edit> edits) {
        if (eventBus != null) eventBus.call(new BlockPlaceCompleteEvent(player, currentWorld, edits));
    }

    private boolean allowPlant(BlockPosition soil, Crop crop) {
        var above = BlockAttachments.above(soil);
        if (!BlockAttachments.inside(currentWorld, above)) return true;
        var ground = BlockAttachments.state(currentWorld, soil);
        var air = BlockAttachments.state(currentWorld, above);
        if (!WheatFarming.canPlantOn(ground) || !air.identifier().equals("minecraft:air")) return true;
        var registry = currentWorld.blockStates();
        var farmland = ground.identifier().equals(WheatFarming.FARMLAND) ? ground
                : registry.type(WheatFarming.FARMLAND).defaultState();
        return allowPlace(List.of(new PlayerBlockPlaceEvent.Edit(soil, ground, farmland),
                new PlayerBlockPlaceEvent.Edit(above, air, crop.state(registry, 0))),
                PlayerBlockPlaceEvent.Cause.SEED);
    }

    private static boolean isDoorItem(int id) {
        int index = ItemRegistry.materialIndex(id);
        return index >= 0 && BlockAttachments.door(ItemRegistry.MATERIALS.get(index).identifier());
    }

    private boolean allowInteract(BlockPosition position, com.jaiden.steorra.api.block.BlockState state) {
        if (eventBus == null) return true;
        var event = new PlayerBlockInteractEvent(player, currentWorld, position, state);
        eventBus.call(event);
        return !event.isCancelled();
    }

    private boolean equipHeldArmor(BedrockInventory.ItemUse use) {
        if (use.hand() != BedrockInventory.ItemUse.MAIN_HAND || use.slot() != player.selectedSlot()
                || !canUseInventory() || openContainer != null || playerInventoryOpen) return false;
        var snapshot = player.inventory();
        var held = snapshot.held();
        int slot = SurvivalSlots.armorSlot(held);
        if (slot < 0) return false;
        var item = BedrockBuilding.stack(currentWorld, held, blockRuntimeIds);
        if (!item.equals(use.item())) {
            resyncInventory();
            return true;
        }
        var equipped = BedrockBuilding.stack(currentWorld, snapshot.equipment().armor().get(slot), blockRuntimeIds);
        handleInventoryChanges(new BedrockInventory.Transaction(null, true, List.of(
                new BedrockInventory.Action(BedrockInventory.Action.CONTAINER, BedrockInventory.PLAYER_INVENTORY,
                        snapshot.selectedSlot(), item, equipped),
                new BedrockInventory.Action(BedrockInventory.Action.CONTAINER, BedrockInventory.ARMOR_WINDOW,
                        slot, equipped, item))));
        return true;
    }

    private void handleItemUse(BedrockInventory.ItemUse use, float yaw) {
        handleItemUse(use, yaw, player.pitch(), posture == Posture.CROUCHING);
    }

    private void handleItemUse(BedrockInventory.ItemUse use, float yaw, float pitch, boolean crouching) {
        if (!buildingReady() || use == null) return;
        var block = use.clickedBlock();
        var clicked = block == null ? null : new BlockPosition(block.x(), block.y(), block.z());
        if (eventBus != null) {
            var event = new PlayerItemUseEvent(player, use.item().itemId(), use.slot(),
                    use.action() == BedrockInventory.ItemUse.USE_IN_AIR ? "AIR" : "BLOCK", clicked);
            eventBus.call(event);
            if (event.isCancelled()) {
                if (clicked != null) {
                    sendAuthoritativeBlock(clicked);
                    if (use.action() == BedrockInventory.ItemUse.PLACE) {
                        var target = BedrockBuilding.placementTarget(player, use);
                        if (target != null) {
                            sendAuthoritativeBlock(target);
                            if (isDoorItem(use.item().itemId())) {
                                var upper = BlockAttachments.above(target);
                                if (BlockAttachments.inside(currentWorld, upper)) sendAuthoritativeBlock(upper);
                            }
                        }
                    }
                }
                sendBuildingInventory(false);
                return;
            }
        }
        if (use.action() == BedrockInventory.ItemUse.USE_IN_AIR) {
            if (equipHeldArmor(use) || handleFishing(use, yaw, pitch) || handleThrow(use, yaw, pitch)) return;
            if (use.item().itemId() == ItemRegistry.BOW_ITEM_ID) startBowUse(use, System.nanoTime());
            else handleFoodUse(use, System.nanoTime());
            return;
        }
        if (use.action() != BedrockInventory.ItemUse.PLACE || clicked == null) return;
        if (canUseInventory() && !crouching && BedrockBuilding.inReach(player, clicked)) {
            var clickedState = BlockAttachments.state(currentWorld, clicked);
            String identifier = clickedState.identifier();
            if (identifier.equals(Brewing.STAND) || EquipmentWorkstation.isAnvil(identifier) || identifier.equals(EquipmentWorkstation.TABLE)) {
                if (use.hand() == BedrockInventory.ItemUse.MAIN_HAND && use.slot() == player.selectedSlot()
                        && player.takesSurvivalDamage() && allowInteract(clicked, clickedState))
                    openWorkstation(clicked, identifier);
                return;
            }
            if (identifier.equals(CraftingRecipe.TABLE_BLOCK) && use.hand() == BedrockInventory.ItemUse.MAIN_HAND
                    && player.takesSurvivalDamage()) {
                if (!allowInteract(clicked, clickedState)) return;
                openBlockInventory(clicked, ContainerKind.TABLE);
                return;
            }
            if (FurnaceState.isFurnace(identifier) && use.hand() == BedrockInventory.ItemUse.MAIN_HAND
                    && player.takesSurvivalDamage()) {
                if (!allowInteract(clicked, clickedState)) return;
                openBlockInventory(clicked, ContainerKind.FURNACE);
                return;
            }
            if (BlockAttachments.sign(identifier)) {
                if (canBuild() && allowInteract(clicked, clickedState)) openSign(clicked);
                return;
            }
            if (BlockAttachments.toggleable(identifier)) {
                if (allowInteract(clicked, clickedState)) {
                    var next = BlockAttachments.changed(currentWorld, clickedState,
                            Map.of("open_bit", !Boolean.TRUE.equals(clickedState.properties().get("open_bit"))));
                    var registry = currentWorld.blockStates();
                    if (next != null && currentWorld.compareAndSetBlockStateId(clicked, registry.stateId(clickedState),
                            registry.stateId(next)).isPresent()) return;
                }
                sendAuthoritativeBlock(clicked);
                return;
            }
            if (BlockAttachments.door(identifier)) {
                if (!allowInteract(clicked, clickedState)) {
                    var lower = BlockAttachments.upperDoor(clickedState) ? BlockAttachments.below(clicked) : clicked;
                    sendAuthoritativeBlock(lower);
                    var upper = BlockAttachments.above(lower);
                    if (BlockAttachments.inside(currentWorld, upper)) sendAuthoritativeBlock(upper);
                    return;
                }
                BlockAttachments.toggleDoor(currentWorld, clicked, clickedState);
                return;
            }
            if (storage != null && identifier.equals(HopperTransfers.BLOCK)) {
                if (!allowInteract(clicked, clickedState)) return;
                openBlockInventory(clicked, ContainerKind.HOPPER);
                return;
            }
            if (storage != null && identifier.equals(BlockAttachments.ENDER_CHEST)) {
                if (!allowInteract(clicked, clickedState)) return;
                openBlockInventory(clicked, ContainerKind.ENDER_CHEST);
                return;
            }
            if (storage != null && identifier.equals(BlockAttachments.CHEST)) {
                if (!allowInteract(clicked, clickedState)) return;
                openBlockInventory(clicked, ContainerKind.CHEST);
                return;
            }
        }
        if (use.item().itemId() == ItemRegistry.vanillaRuntimeId(Brewing.BOTTLE)) {
            fillGlassBottle(use, clicked);
            return;
        }
        if (handleFishing(use, yaw, pitch) || handleThrow(use, yaw, pitch)) return;
        var bucket = Bucket.byItemId(use.item().itemId());
        if (bucket != null) {
            handleBucketUse(use, clicked, bucket);
            return;
        }
        if (use.item().itemId() == ItemRegistry.FLINT_AND_STEEL_ITEM_ID) {
            handleFlintAndSteel(use, clicked);
            return;
        }
        if (!canBuild()) return;
        if (useToolOnBlock(use, clicked)) return;
        int material = ItemRegistry.materialIndex(use.item().itemId());
        var crop = material < 0 ? null : Crop.fromSeed(ItemRegistry.MATERIALS.get(material).identifier());
        if (material == ItemRegistry.materialIndex(Crop.BONE_MEAL)
                && use.hand() == BedrockInventory.ItemUse.MAIN_HAND && use.slot() == player.selectedSlot()
                && player.heldItem().materialIndex() == material && BedrockBuilding.inReach(player, clicked)) {
            var state = BlockAttachments.state(currentWorld, clicked);
            int age = Crop.age(state);
            boolean applied = false;
            var plantedCrop = Crop.fromBlock(state.identifier());
            if (plantedCrop != null && age >= 0 && age < Crop.MATURE && allowInteract(clicked, state)) {
                var grown = plantedCrop.state(currentWorld.blockStates(), Math.min(age + 3, Crop.MATURE));
                var event = new BlockGrowEvent(currentWorld, clicked, state, grown);
                if (eventBus != null) eventBus.call(event);
                applied = !event.isCancelled() && currentWorld == player.world()
                        && player.fertilize(clicked, use.slot(), state, grown);
            }
            if (applied) publishPlayerState();
            else sendAuthoritativeBlock(clicked);
            sendBuildingInventory(false);
            return;
        }
        if (crop != null && use.hand() == BedrockInventory.ItemUse.MAIN_HAND
                && use.face() == 1 && storage != null && BuildingHotbar.validSlot(use.slot())
                && BedrockBuilding.inReach(player, clicked)) {
            var above = BlockAttachments.above(clicked);
            var oldSoil = BlockAttachments.state(currentWorld, clicked);
            var oldAbove = BlockAttachments.inside(currentWorld, above)
                    ? BlockAttachments.state(currentWorld, above) : null;
            boolean planted = allowPlant(clicked, crop) && player.world() == currentWorld
                    && player.plantCrop(clicked, use.slot(), crop);
            sendBuildingInventory(false);
            if (planted) {
                completePlacement(List.of(new PlayerBlockPlaceEvent.Edit(clicked, oldSoil,
                        BlockAttachments.state(currentWorld, clicked)), new PlayerBlockPlaceEvent.Edit(above,
                        oldAbove, BlockAttachments.state(currentWorld, above))));
                publishPlayerState();
            }
            else {
                sendAuthoritativeBlock(clicked);
                if (BlockAttachments.inside(currentWorld, above)) sendAuthoritativeBlock(above);
            }
            return;
        }
        BlockPosition target = BedrockBuilding.placementTarget(player, use);
        boolean placed = false;
        BedrockBuilding.Placement placement = null;
        String customId = "";
        if (target != null && use.hand() == BedrockInventory.ItemUse.MAIN_HAND && BuildingHotbar.validSlot(use.slot())) {
            var item = BedrockBuilding.stack(player, use.slot(), blockRuntimeIds);
            if (item.itemId() != 0 && item.itemId() == use.item().itemId()) {
                placement = BedrockBuilding.resolvePlacement(currentWorld, use, target, yaw);
                if (placement != null && !placementOverlapsPlayer(placement)
                        && allowPlacement(placement)) {
                    customId = player.activeInventory().slots().get(use.slot()).metadata().customId();
                    placed = player.placeFromHotbar(placement.position(), use.slot(), item.itemId(),
                            placement.expected(), placement.replacement(),
                            placement.upperExpected(), placement.upperReplacement());
                }
            }
        }
        if (!placed && target != null) {
            sendAuthoritativeBlock(target);
            if (placement != null && !target.equals(placement.position())) sendAuthoritativeBlock(placement.position());
            var upper = BlockAttachments.above(target);
            if (isDoorItem(use.item().itemId()) && BlockAttachments.inside(currentWorld, upper)) {
                sendAuthoritativeBlock(upper);
            }
        }
        sendBuildingInventory(false);
        if (placed) {
            var edits = new java.util.ArrayList<PlayerBlockPlaceEvent.Edit>();
            edits.add(new PlayerBlockPlaceEvent.Edit(placement.position(), placement.expected(), placement.replacement()));
            if (placement.upperReplacement() != null) edits.add(new PlayerBlockPlaceEvent.Edit(
                    BlockAttachments.above(placement.position()), placement.upperExpected(), placement.upperReplacement()));
            if (eventBus != null) eventBus.call(new BlockPlaceCompleteEvent(player, currentWorld, edits, customId));
            if (BlockAttachments.sign(placement.replacement().identifier())) openSign(placement.position());
            publishPlayerState();
        }
    }

    private boolean useToolOnBlock(BedrockInventory.ItemUse use, BlockPosition position) {
        var held = player.heldItem();
        if (held.count() == 0) return false;
        var tool = ItemRegistry.MATERIALS.get(held.materialIndex()).miningTool().type();
        if (tool != MiningTool.ToolType.HOE && tool != MiningTool.ToolType.AXE) return false;
        if (use.hand() != BedrockInventory.ItemUse.MAIN_HAND || use.slot() != player.selectedSlot()
                || !BedrockBuilding.inReach(player, position)
                || !BedrockBuilding.stack(currentWorld, held, blockRuntimeIds).equals(use.item())) return true;
        var state = BlockAttachments.state(currentWorld, position);
        var replacement = BedrockBuilding.toolReplacement(currentWorld, position, state, tool, use.face());
        if (replacement == null) return false;
        var edits = List.of(new PlayerBlockPlaceEvent.Edit(position, state, replacement));
        var states = currentWorld.blockStates();
        if (allowInteract(position, state) && allowPlace(edits, PlayerBlockPlaceEvent.Cause.ITEM)
                && buildingReady() && canBuild() && player.selectedSlot() == use.slot() && player.heldItem().equals(held)
                && currentWorld.compareAndSetBlockStateId(position, states.stateId(state), states.stateId(replacement)).isPresent()) {
            player.wearSelectedDurableItem();
            completePlacement(edits);
            publishPlayerState();
        }
        sendAuthoritativeBlock(position);
        sendPacket(new BedrockInventory.HotbarItem(use.slot(), BedrockBuilding.stack(player, use.slot(), blockRuntimeIds)), true);
        return true;
    }

    private void handleFlintAndSteel(BedrockInventory.ItemUse use, BlockPosition clicked) {
        if (!canBuild() || storage == null || use.hand() != BedrockInventory.ItemUse.MAIN_HAND
                || !BuildingHotbar.validSlot(use.slot()) || !BedrockBuilding.inReach(player, clicked)
                || player.selectedSlot() != use.slot()) return;
        var held = BedrockBuilding.stack(player, use.slot(), blockRuntimeIds);
        if (held.itemId() != ItemRegistry.FLINT_AND_STEEL_ITEM_ID) return;
        var state = BlockAttachments.state(currentWorld, clicked);
        boolean ignited = false;
        if (state.identifier().equals("minecraft:tnt")) {
            if (allowInteract(clicked, state)) ignited = storage.primeTnt(clicked);
        } else {
            var target = BedrockBuilding.placementTarget(player, use);
            if (target != null && BedrockBuilding.inReach(player, target)
                    && BlockAttachments.state(currentWorld, target).identifier().equals("minecraft:air")) {
                var support = BlockAttachments.below(target);
                if (!BlockAttachments.inside(currentWorld, support)) return;
                String supportId = BlockAttachments.state(currentWorld, support).identifier();
                if (supportId.equals("minecraft:air") || supportId.contains("water")
                        || supportId.contains("lava") || supportId.equals("minecraft:fire")) return;
                var server = Server.getInstance();
                if (server != null && server.getWorldManager() != null) {
                    var worlds = server.getWorldManager();
                    var edits = Portals.ignition(worlds, currentWorld, target);
                    if (!edits.isEmpty()) {
                        if (allowPlace(edits, PlayerBlockPlaceEvent.Cause.ITEM)
                                && Portals.activate(worlds, currentWorld, target, edits)) {
                            completePlacement(edits);
                            player.wearSelectedDurableItem();
                            publishPlayerState();
                        } else sendAuthoritativeBlock(target);
                        sendBuildingInventory(false);
                        return;
                    }
                }
                var before = BlockAttachments.state(currentWorld, target);
                var fire = currentWorld.blockStates().type("minecraft:fire").defaultState();
                var edit = new PlayerBlockPlaceEvent.Edit(target, before, fire);
                if (allowPlace(List.of(edit), PlayerBlockPlaceEvent.Cause.ITEM)) {
                    ignited = currentWorld.compareAndSetBlockStateId(target,
                            currentWorld.blockStates().stateId(before), currentWorld.blockStates().stateId(fire)).isPresent();
                    if (ignited) completePlacement(List.of(edit));
                }
                if (!ignited) sendAuthoritativeBlock(target);
            }
        }
        if (ignited) {
            player.wearSelectedDurableItem();
            publishPlayerState();
        } else sendAuthoritativeBlock(clicked);
        sendBuildingInventory(false);
    }

    private void fillGlassBottle(BedrockInventory.ItemUse use, BlockPosition clicked) {
        if (!player.takesSurvivalDamage() || openContainer != null || playerInventoryOpen || !canUseInventory()
                || use.hand() != BedrockInventory.ItemUse.MAIN_HAND || use.slot() != player.selectedSlot()
                || !BedrockBuilding.inReach(player, clicked)) return;
        var target = BedrockBuilding.bucketTarget(player, Bucket.EMPTY, clicked, BedrockBuilding.placementTarget(player, use));
        if (target == null || !BedrockBuilding.inReach(player, target)) return;
        var water = BlockAttachments.state(currentWorld, target);
        if (Bucket.source(water) != Bucket.WATER || !PlayerCollision.unobstructed(currentWorld, player.x(),
                player.y(), player.z(), target.x() + 0.5, target.y() + 0.5, target.z() + 0.5)) return;
        var inventory = player.inventory();
        var updated = Brewing.fillBottle(inventory);
        if (updated != null && allowInteract(target, water)) {
            var event = new InventoryTransactionEvent(player, inventory.contents(), updated);
            if (eventBus != null) eventBus.call(event);
            if (!event.isCancelled() && buildingReady() && player.world() == currentWorld
                    && BedrockBuilding.inReach(player, target) && BlockAttachments.state(currentWorld, target).equals(water)
                    && player.commitWorkstation(inventory, updated, 0)) publishPlayerState();
        }
        sendBuildingInventory(false);
    }

    private void handleBucketUse(BedrockInventory.ItemUse use, BlockPosition clicked, Bucket bucket) {
        if (!BedrockBuilding.inReach(player, clicked)) return;
        var adjacent = BedrockBuilding.placementTarget(player, use);
        var target = BedrockBuilding.bucketTarget(player, bucket, clicked, adjacent);
        SteorraPlayer.BucketResult result = null;
        if (storage != null && canBuild() && openContainer == null && !playerInventoryOpen
                && use.hand() == BedrockInventory.ItemUse.MAIN_HAND && target != null
                && BedrockBuilding.inReach(player, target)
                && PlayerCollision.unobstructed(currentWorld, player.x(), player.y(), player.z(),
                        target.x() + 0.5, target.y() + 0.5, target.z() + 0.5)) {
            var world = currentWorld;
            var current = BlockAttachments.state(world, target);
            var before = player.inventory();
            int mode = player.gameMode();
            boolean evaporates = bucket.evaporates(world.settings().dimensionId());
            boolean allowed = use.slot() == before.selectedSlot() && before.held().count() > 0
                    && before.held().materialIndex() == ItemRegistry.materialIndex(bucket.item())
                    && (bucket == Bucket.EMPTY
                    ? Bucket.source(current) != null && allowBreak(player, target, current, PlayerBlockBreakEvent.Cause.BUCKET)
                    : bucket.canPourInto(current) && allowPlace(List.of(new PlayerBlockPlaceEvent.Edit(target,
                            current, world.blockStates().type(bucket.liquid()).defaultState())),
                            PlayerBlockPlaceEvent.Cause.BUCKET));
            if (allowed && currentWorld == world && player.world() == world && player.gameMode() == mode
                    && player.inventory() == before) result = player.useBucket(target, use.slot(), bucket, current);
            if (result != null && evaporates) {
                sendAuthoritativeBlock(target);
                sendPacket(TextPacket.raw("The water evaporated."), true);
            } else if (result != null && eventBus != null) {
                if (bucket == Bucket.EMPTY)
                    eventBus.call(new BlockBreakCompleteEvent(player, currentWorld, target, current));
                else completePlacement(List.of(new PlayerBlockPlaceEvent.Edit(target, current,
                        BlockAttachments.state(currentWorld, target))));
            }
        }
        if (result != null && result.dropped().count() != 0) {
            storage.drop(result.dropped(), player.x(), player.y() - BedrockProtocol.PLAYER_POSITION_OFFSET + 0.15F, player.z());
        }
        sendBuildingInventory(false);
        if (result == null || !clicked.equals(target)) sendAuthoritativeBlock(clicked);
        if (adjacent != null && (result == null || !adjacent.equals(target))) sendAuthoritativeBlock(adjacent);
        if (result != null) publishPlayerState();
    }

    private boolean placementOverlapsPlayer(BedrockBuilding.Placement placement) {
        if (overlapsPlacement(placement, player.x(), player.y(), player.z(), posture.height())) return true;
        if (playerTracker == null) return false;
        return playerTracker.snapshot().stream().anyMatch(other -> other.world() == currentWorld
                && other.runtimeId() != player.entityRuntimeId() && other.gameMode() != 6
                && overlapsPlacement(placement, other.position().x(), other.position().y(),
                other.position().z(), other.metadata().height()));
    }

    private boolean overlapsPlacement(BedrockBuilding.Placement placement, float x, float eyeY, float z, float height) {
        float feetY = eyeY - BedrockProtocol.PLAYER_POSITION_OFFSET;
        return PlayerCollision.overlapsPlacement(currentWorld, placement.position(), placement.replacement(),
                x, feetY, z, height) || placement.upperReplacement() != null
                && PlayerCollision.overlapsPlacement(currentWorld, BlockAttachments.above(placement.position()),
                placement.upperReplacement(), x, feetY, z, height);
    }

    void scheduleMobViewRefresh() {
        if (!mobViewRefreshQueued.compareAndSet(false, true)) return;
        transport.execute(() -> {
            mobViewRefreshQueued.set(false);
            refreshMobView();
        });
    }

    private void refreshMobView() {
        if (player == null || !player.initialized() || currentWorld == null || playerTracker == null
                || transport.isClosed()) return;
        mobView.refresh(playerTracker.mobs(), currentWorld, chunkView, packet -> sendPacket(packet, true));
        var nextProjectiles = new HashMap<Long, BedrockPlayerTracker.Projectile>();
        for (var shot : playerTracker.projectiles()) {
            if (shot.world() != currentWorld || !isWatching(new BlockPosition((int) Math.floor(shot.x()),
                    (int) Math.floor(shot.y()), (int) Math.floor(shot.z())))) continue;
            nextProjectiles.put(shot.id(), shot);
            float yaw = (float) Math.toDegrees(Math.atan2(-shot.velocityX(), shot.velocityZ()));
            var previous = visibleProjectiles.get(shot.id());
            if (previous == null) sendPacket(new AddActorPacket(shot.id(), shot.actor(),
                    shot.x(), shot.y(), shot.z(), yaw, 0.25F, 0.25F, 1, 1, false, false), true);
            else if (previous.x() != shot.x() || previous.y() != shot.y() || previous.z() != shot.z())
                sendPacket(new MoveActorAbsolutePacket(shot.id(), shot.x(), shot.y(), shot.z(), yaw, false), true);
        }
        for (long id : visibleProjectiles.keySet()) {
            if (!nextProjectiles.containsKey(id)) sendPacket(new RemoveActorPacket(id), true);
        }
        visibleProjectiles.clear();
        visibleProjectiles.putAll(nextProjectiles);
        var hooks = playerTracker.hooks();
        if (hooks.isEmpty() && visibleHooks.isEmpty()) return;
        var nextHooks = new HashMap<Long, FishingHook>();
        for (var hook : hooks) {
            var body = hook.body();
            if (body.world() != currentWorld || !isWatching(new BlockPosition((int) Math.floor(body.x()),
                    (int) Math.floor(body.y()), (int) Math.floor(body.z())))) continue;
            nextHooks.put(body.id(), hook);
            var previous = visibleHooks.get(body.id());
            if (previous == null) sendPacket(new AddActorPacket(body.id(), "minecraft:fishing_hook",
                    body.x(), hook.displayY(), body.z(), 0, 0.25F, 0.25F, 1, 1, false, false, body.ownerId()), true);
            else if (previous.body() != body || previous.displayY() != hook.displayY())
                sendPacket(new MoveActorAbsolutePacket(body.id(), body.x(), hook.displayY(), body.z(), 0, false), true);
            if (body.ownerId() == player.entityRuntimeId() && hook.biteTicks() > 0
                    && (previous == null || previous.biteTicks() == 0))
                sendPacket(TextPacket.raw("Fish on! Reel in now."), true);
        }
        for (long id : visibleHooks.keySet()) {
            if (!nextHooks.containsKey(id)) sendPacket(new RemoveActorPacket(id), true);
        }
        visibleHooks.clear();
        visibleHooks.putAll(nextHooks);
    }

    void schedulePlayerViewRefresh() {
        if (!playerViewRefreshQueued.compareAndSet(false, true)) return;
        transport.execute(() -> {
            playerViewRefreshQueued.set(false);
            if (player == null || currentWorld == null || !player.initialized() || playerTracker == null) return;
            Server server = Server.getInstance();
            long tick = server == null ? 0 : server.getTickCount();
            playerView.refresh(playerTracker.snapshot(), player.entityRuntimeId(), currentWorld, chunkView,
                    player.uniqueId(), playerTracker.nameTags(),
                    tick, packet -> sendPacket(packet, true));
        });
    }

    void relaySwing(World world, AnimatePacket animation) {
        transport.execute(() -> {
            if (player != null && currentWorld == world && playerView.sees(animation.actorRuntimeId())) {
                sendPacket(animation, true);
            }
        });
    }

    void relayVitalEvent(World world, ActorEventPacket event) {
        transport.execute(() -> {
            if (player != null && currentWorld == world && playerView.sees(event.runtimeId())) sendPacket(event, true);
        });
    }

    private void handleText(TextPacket packet) {
        if (packet.type() != TextPacket.Type.CHAT || state != State.PLAY || player == null
                || !player.initialized() || playerTracker == null) return;
        String message = packet.message().strip();
        if (message.startsWith("/")) {
            handleCommand(message);
            return;
        }
        if (!message.isEmpty() && message.codePoints().noneMatch(Character::isISOControl)) {
            if (eventBus != null) {
                var event = new PlayerChatEvent(player, message);
                eventBus.call(event);
                if (event.isCancelled()) return;
                message = event.message();
            }
            playerTracker.chat(this, message);
        }
    }

    private void sendAvailableCommands(CommandManager commands) {
        var entries = new ArrayList<BedrockCommands.Entry>();
        for (var command : commands.getCommands(commandSender)) {
            boolean takesArguments = !command.getUsage().equals("/" + command.getName());
            entries.add(new BedrockCommands.Entry(command.getName().toLowerCase(Locale.ROOT),
                    command.getDescription(), takesArguments));
            for (String alias : command.getAliases()) {
                if (alias.matches("[a-zA-Z0-9_-]+")) {
                    entries.add(new BedrockCommands.Entry(alias.toLowerCase(Locale.ROOT),
                            command.getDescription(), takesArguments));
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

    private void sendAbilities() {
        sendPacket(new BedrockInventory.Abilities(player.entityUniqueId(), player.gameMode(), isOperator()), true);
    }

    private void sendCurrentGameMode() {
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
            sendBuildingInventory(false);
            publishPlayerState();
            result.accept(true);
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
            closeActiveInventory();
            blockBreakProcessor.reset(currentWorld);
            fallTracker.reset();
            nextNutritionNanos = 0;
            player.setCommandGameMode(mode);
            if (!player.takesSurvivalDamage()) {
                burnTicks = 0;
                heatCooldown = 0;
            }
            sendCurrentGameMode();
            if (player.takesSurvivalDamage()) sendVitals(player.inputTick(), true);
            if (mode == 1) {
                sendPacket(new BedrockInventory.CreativeContent(BedrockItems.catalogue(currentWorld, blockRuntimeIds)), true);
            }
            sendBuildingInventory(true);
            sendArmorInventory();
            sendCursor(player.activeInventory());
            updatePlayerActorData(false, BedrockPlayerMovement.breathing(player, posture));
            publishPlayerState();
            result.accept(true);
        });
    }

    void teleport(SteorraPlayer requested, World world, BlockPosition feet,
                  java.util.function.BooleanSupplier guard, CompletableFuture<Boolean> result) {
        transport.execute(() -> {
            try {
                if (transport.isClosed() || disconnecting || !buildingReady() || player != requested
                        || currentWorld != world || awaitingTeleport || result.isCancelled()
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
                closeActiveInventory();
                moveToDestination(player.inputTick(), false, target);
                result.complete(true);
            } catch (RuntimeException error) {
                result.completeExceptionally(error);
            }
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
            if (openContainer != null) closeBlockInventory(true);
            moveToWorldSpawn(player.inputTick(), false);
            commandSender.sendMessage("Teleported to spawn.");
        });
    }

    private void handleCommand(String text) {
        var server = Server.getInstance();
        if (server == null || state != State.PLAY || player == null || !player.initialized()
                || text.isBlank() || text.length() > 1000 || text.codePoints().anyMatch(Character::isISOControl)) return;
        server.getScheduler().runSyncTask(new SyncTask() {
            @Override public void run() {
                if (transport.isClosed()) return;
                var command = new PlayerCommandEvent(player, text);
                if (eventBus != null) eventBus.call(command);
                if (!command.isCancelled()) server.getCommandManager().executeCommand(commandSender, command.command());
            }
        });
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
        transport.execute(() -> sendBlockChangeIfVisible(change));
    }

    @Override
    public void onBlockBreakProgress(BlockBreakProgress progress) {
        transport.execute(() -> sendBlockBreakProgressIfVisible(progress));
    }

    public void close() {
        try {
            closePlayer();
        } finally {
            if (ownsAdmission) {
                ownsAdmission = false;
                policy.leave(identity.identity());
            }
        }
    }

    private void closePlayer() {
        Server server = Server.getInstance();
        if (player != null && player.initialized() && eventBus != null) {
            var quit = new PlayerQuitEvent(player, server != null && !server.isRunning());
            eventBus.call(quit);
            if (!quit.serverStopping() && quit.shouldDropInventory()) dropDeathLoot();
        }
        if (player != null && player.initialized() && !player.closed()
                && (playerInventoryOpen || openContainer != null || player.activeInventory().cursor().count() > 0)) {
            settleWindow(craftingGridWidth(), false);
        }
        if (playerTracker != null) playerTracker.leave(this);
        playerView.clear();
        World world = currentWorld;
        if (world != null) blockBreakProcessor.reset(world);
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

    private void attachWorld(World world) {
        if (currentWorld == world) return;
        detachWorld();
        currentWorld = world;
        currentWorld.addBlockChangeListener(this);
        currentWorld.addBlockBreakProgressListener(this);
        Server server = Server.getInstance();
        BuildingStorage defaultStorage = server == null ? null : server.getBuildingStorage(world);
        if (defaultStorage != null && defaultStorage.world() == world) {
            storage = defaultStorage;
            storage.listen(storageListener);
        }
    }

    public void transferToWorld(SteorraPlayer requestedPlayer, World target, Consumer<Boolean> result) {
        transport.execute(() -> startTransfer(requestedPlayer, target, null, result));
    }

    private void startTransfer(SteorraPlayer requestedPlayer, World target, PortalLink link, Consumer<Boolean> result) {
        boolean accepted = state == State.PLAY && player == requestedPlayer && player != null
                && player.initialized() && player.alive() && currentWorld != null && target != null
                && !target.closed() && pendingWorldChange == null
                && currentWorld != target
                && target.settings().dimensionId() >= 0 && target.settings().dimensionId() <= 2;
        if (accepted && eventBus != null) {
            var event = new PlayerWorldChangeEvent(player, currentWorld, target);
            eventBus.call(event);
            accepted = !event.isCancelled();
        }
        if (accepted && link != null && !link.frame().isEmpty()) {
            if (eventBus != null) {
                var placement = new PlayerBlockPlaceEvent(player, target, link.frame(), PlayerBlockPlaceEvent.Cause.ITEM);
                eventBus.call(placement);
                accepted = !placement.isCancelled();
            }
            if (accepted) {
                accepted = link.create(target);
                if (accepted && eventBus != null) eventBus.call(new BlockPlaceCompleteEvent(player, target, link.frame()));
            }
        }
        if (accepted) {
            pendingLanding = link == null ? null : link.feet();
            closeActiveInventory();
            setDrawingBow(null);
            blockBreakProcessor.reset(currentWorld);
            pendingWorldChange = target;
            pendingWorldChangeNanos = System.nanoTime();
            if (target.settings().dimensionId() == currentWorld.settings().dimensionId()) {
                finishWorldChange();
                result.accept(true);
                return;
            }
            var spawn = pendingLanding == null ? target.settings().spawn() : pendingLanding;
            sendPacket(new ChangeDimensionPacket(target.settings().dimensionId(), spawn.x() + 0.5F,
                    spawn.y() + BedrockProtocol.PLAYER_POSITION_OFFSET, spawn.z() + 0.5F, false), true);
        }
        result.accept(accepted);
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
                sendBuildingInventory(false);
                publishPlayerState();
            }
            result.accept(remainder);
        });
    }

    private void finishWorldChange() {
        World target = pendingWorldChange;
        if (target == null || player == null || target.closed()) return;
        pendingWorldChange = null;
        pendingWorldChangeNanos = 0;
        attachWorld(target);
        if (playerTracker != null) playerTracker.clearHook(this);
        LOCATION_EPOCH.incrementAndGet(this);
        var landing = pendingLanding;
        pendingLanding = null;
        mustExitPortal = true;
        portalTarget = null;
        portalTicks = 0;
        if (landing != null && PlayerCollision.safeLanding(target, landing)) {
            player.moveToWorld(target, landing, lastPlayerInputTick);
        } else {
            player.moveToWorld(target);
            player.updateInput(player.x(), player.y(), player.z(), player.pitch(), player.yaw(), player.headYaw(),
                    player.onGround(), lastPlayerInputTick);
        }
        fallTracker.reset();
        posture = Posture.STANDING;
        air = PlayerActorDataPacket.MAX_AIR;
        respirationTicks = 0;
        drowningTicks = 0;
        contactCooldown = 0;
        lastActorData = null;
        descendingSince = 0;
        sprintReset = false;
        lastPlayerAuthInput = null;
        lastCorrectionNanos = 0;
        sendPacket(new SetTimePacket(target.dayTime()), true);
        syncWeather();
        sendTeleport(lastPlayerInputTick);
        updatePlayerActorData(false, true);
        updateChunkView(SPAWN_CHUNK_RADIUS);
    }

    private void detachWorld() {
        finishScreen(-1);
        trackChunkStream(false);
        preparingChunks.clear();
        if (storage != null) storage.unlisten(storageListener);
        storage = null;
        openContainer = null;
        openPair = null;
        containerKind = null;
        playerInventoryOpen = false;
        sentBlockContents = null;
        sentFurnace = null;
        visibleDrops.clear();
        visibleOrbs.clear();
        visibleTnt.clear();
        visibleProjectiles.clear();
        visibleHooks.clear();
        signEditor = null;
        mobView.clear();
        World world = currentWorld;
        currentWorld = null;
        if (world != null) {
            if (!world.closed()) {
                for (ChunkPos position : chunkView.positions()) {
                    world.releaseChunk(position.x(), position.z());
                }
            }
            world.removeBlockChangeListener(this);
            world.removeBlockBreakProgressListener(this);
        }
        chunkView.clear();
    }

    private void sendBlockChangeIfVisible(BlockChange change) {
        if ((state != State.PLAY && state != State.AWAITING_START_GAME)
                || currentWorld != change.world() || !isWatching(change.position())) {
            return;
        }

        BlockPosition position = change.position();
        int currentState = currentWorld.blockStateId(position.x(), position.y(), position.z());
        sendAuthoritativeBlock(position, currentState);
        if (currentState == change.newStateId()) {
            String id = change.newState().identifier();
            if (id.equals(BlockAttachments.CHEST) || id.equals(BlockAttachments.ENDER_CHEST)) sendChestData(position);
            if (id.equals(BlockAttachments.CHEST) || change.oldState().identifier().equals(BlockAttachments.CHEST)) {
                for (var offset : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    var neighbor = new BlockPosition(position.x() + offset[0], position.y(), position.z() + offset[1]);
                    if (isWatching(neighbor)) sendChestData(neighbor);
                }
            }
            if (openContainer != null && !canUseBlockInventory(openContainer)) closeBlockInventory(true);
        }
        if (currentState == change.newStateId() && change.newState().identifier().equals("minecraft:air")) {
            int oldRuntimeId = blockRuntimeIds.runtimeId(change.oldState());
            sendPacket(new LevelEventPacket(LevelEventPacket.PARTICLE_DESTROY_BLOCK,
                    position.x(), position.y(), position.z(), oldRuntimeId), true);
        }
    }

    private void sendBlockBreakProgressIfVisible(BlockBreakProgress progress) {
        if (state != State.PLAY || currentWorld != progress.world() || !isWatching(progress.position())) return;

        BlockPosition position = progress.position();
        if (progress.phase() != BlockBreakProgress.Phase.STOP
                && currentWorld.blockState(position.x(), position.y(), position.z()).identifier().equals("minecraft:air")) {
            return;
        }
        int eventId = switch (progress.phase()) {
            case START -> LevelEventPacket.BLOCK_START_BREAK;
            case SPEED -> LevelEventPacket.BLOCK_BREAK_SPEED;
            case STOP -> LevelEventPacket.BLOCK_STOP_BREAK;
        };
        int data = progress.phase() == BlockBreakProgress.Phase.STOP
                ? 0
                : breakSpeedData(progress.ticksToBreak());
        sendPacket(new LevelEventPacket(eventId, position.x(), position.y(), position.z(), data), true);
    }

    private void sendAuthoritativeBlock(BlockPosition position) {
        if (currentWorld == null || state != State.PLAY) return;
        sendAuthoritativeBlock(position, currentWorld.blockStateId(position.x(), position.y(), position.z()));
    }

    private void sendAuthoritativeBlock(BlockPosition position, int stateId) {
        int runtimeId = blockRuntimeIds.runtimeId(currentWorld.blockStates().state(stateId));
        sendPacket(new UpdateBlockPacket(
                new BedrockBinary.BlockPosition(position.x(), position.y(), position.z()),
                runtimeId, UpdateBlockPacket.FLAG_NETWORK,
                UpdateBlockPacket.DATA_LAYER_NORMAL
        ), true);
    }

    private static int breakSpeedData(int ticksToBreak) {
        if (ticksToBreak <= 0) return 0;
        return Math.max(1, Math.min(65_535, (int) Math.round(65_535.0D / ticksToBreak)));
    }

    private boolean isWatching(BlockPosition position) {
        return chunkView.contains(new ChunkPos(Math.floorDiv(position.x(), 16), Math.floorDiv(position.z(), 16)));
    }

    private static int ticksBetween(long current, long previous) {
        long gap = current - previous;
        return Long.compareUnsigned(gap, 20) > 0 ? 20 : (int) gap;
    }

    private void sendMovementCorrection(PlayerAuthInputPacket input) {
        long now = System.nanoTime();
        if (lastCorrectionNanos != 0 && now - lastCorrectionNanos < CORRECTION_INTERVAL) return;
        lastCorrectionNanos = now;
        sendPacket(new CorrectPlayerMovePredictionPacket(player.x(), player.y(), player.z(),
                input.pitch(), input.yaw(), player.onGround(), input.inputTick()), true);
    }

    private boolean handleFall(float previousY, boolean grounded, PlayerAuthInputPacket input) {
        double feet = player.y() - BedrockProtocol.PLAYER_POSITION_OFFSET;
        if (!currentWorld.rules().fallDamage() || !player.takesSurvivalDamage() || posture == Posture.SWIMMING
                || (fallTracker.tracking() || !grounded || previousY > player.y())
                && PlayerCollision.inWater(currentWorld, player.x(), feet + 0.01, player.z())) {
            fallTracker.reset();
            return false;
        }
        int damage = fallTracker.accept(previousY, player.y(), grounded);
        if (damage == 0) return false;
        int below = (int) Math.floor(feet - 0.05);
        if (below >= currentWorld.settings().minY() && below <= currentWorld.settings().maxY()
                && currentWorld.blockState((int) Math.floor(player.x()), below, (int) Math.floor(player.z()))
                .identifier().equals("minecraft:hay_block")) damage = (damage + 4) / 5;
        return damagePlayer(damage, " hit the ground too hard.", input.inputTick(), DamageKind.FALL, null);
    }

    private void handleMobFeed(BedrockInventory.ActorUse use) {
        if (!MobSpecies.isFeedItem(use.itemId())
                || use.hand() != BedrockInventory.ItemUse.MAIN_HAND
                || !buildingReady() || playerTracker == null || !canUseInventory() || openContainer != null
                || playerInventoryOpen || !mobView.sees(use.targetRuntimeId())) return;
        long now = System.nanoTime();
        if (lastMobFeedNanos != 0 && now - lastMobFeedNanos < MOB_FEED_INTERVAL) return;
        if (playerTracker.feedMob(playerSnapshot(), use.targetRuntimeId(), use.itemId(),
                () -> player.useHeldItem(use.slot(), use.itemId()))) {
            lastMobFeedNanos = now;
            setEating(null);
            sendPacket(new BedrockInventory.HotbarItem(use.slot(),
                    BedrockBuilding.stack(player, use.slot(), blockRuntimeIds)), true);
            publishPlayerState();
        }
    }

    private void handleMeleeAttack(BedrockInventory.Attack attack) {
        if (!buildingReady() || awaitingTeleport || playerTracker == null || !player.takesSurvivalDamage()
                || openContainer != null || playerInventoryOpen || attack.hand() != BedrockInventory.ItemUse.MAIN_HAND
                || attack.slot() != player.selectedSlot() || attack.targetRuntimeId() == player.entityRuntimeId()) return;
        boolean mob = mobView.sees(attack.targetRuntimeId());
        if (!mob && !(pvpEnabled() && playerView.sees(attack.targetRuntimeId()))) return;
        long now = System.nanoTime();
        if (lastMeleeAttemptNanos != 0 && now - lastMeleeAttemptNanos < CombatSettings.current().swingNanos()) return;
        lastMeleeAttemptNanos = now;
        setEating(null);
        if (mob) {
            var attacker = playerSnapshot();
            var hit = playerTracker.attackMob(attacker, attack.targetRuntimeId(), now, storage,
                    player.heldItem());
            if (hit.isPresent()) {
                onMeleeHit(attacker.equipment());
            }
        }
        else playerTracker.attack(this, currentWorld, attack.targetRuntimeId());
    }

    private void onMeleeHit(BedrockInventory.Equipment used) {
        if (!buildingReady() || !player.takesSurvivalDamage() || !player.alive()) return;
        exertAndSync(0.1F);
        if (lastActorData != null && lastActorData.sprinting()) {
            sprintReset = true;
            updatePlayerActorData(false, BedrockPlayerMovement.breathing(player, posture));
            publishPlayerState();
        }
        if (player.selectedSlot() != used.hotbarSlot()) return;
        var old = player.survivalInventory().slots().get(used.hotbarSlot());
        if (old.count() == 0 || !BedrockBuilding.stack(currentWorld, old, blockRuntimeIds).equals(used.item())) return;
        player.wearSelectedTool(true);
        if (!old.equals(player.survivalInventory().slots().get(used.hotbarSlot()))) {
            sendPacket(new BedrockInventory.HotbarItem(used.hotbarSlot(),
                    BedrockBuilding.stack(player, used.hotbarSlot(), blockRuntimeIds)), true);
            publishPlayerState();
        }
    }

    void receiveMelee(BedrockSession source, World world) {
        if (playerTracker == null || !source.buildingReady() || source.awaitingTeleport || source.currentWorld != world) return;
        long sent = System.nanoTime();
        long sourceEpoch = source.locationEpoch;
        long victimEpoch = locationEpoch;
        var attacker = source.playerSnapshot();
        var target = playerTracker.snapshotOf(this);
        if (target == null || !BedrockMelee.canHit(attacker, target)) return;
        var attackingPlayer = source.player;
        var weapon = attackingPlayer.heldItem();
        transport.execute(() -> {
            if (transport.isClosed() || !buildingReady() || currentWorld != world || !pvpEnabled()) return;
            long now = System.nanoTime();
            var settings = CombatSettings.current();
            if (!settings.timely(sent, now) || sourceEpoch != source.locationEpoch || victimEpoch != locationEpoch
                    || attackingPlayer.closed() || !attackingPlayer.alive() || !attackingPlayer.takesSurvivalDamage()
                    || attackingPlayer.world() != world || source.transport.isClosed()) return;
            if (lastMeleeHitNanos != 0 && now - lastMeleeHitNanos < settings.hurtNanos()) return;
            var current = playerTracker.snapshotOf(source);
            var victim = playerSnapshot();
            if (!BedrockMelee.canHit(current, victim)) return;
            if (attackingPlayer.selectedSlot() != attacker.equipment().hotbarSlot()
                    || !weapon.equals(attackingPlayer.heldItem())) return;
            int damage = ItemRegistry.meleeDamage(attacker.equipment().item().itemId());
            damage = BedrockMelee.baseDamage(attacker, damage, sent);
            if (weapon.count() > 0)
                damage = EnchantmentRegistry.global().attackDamage(weapon, "minecraft:player", damage);
            damage = allowedPvPDamage(attackingPlayer, settings.pvpDamage(damage, false), false);
            if (damage == 0) return;
            String cause = " was slain by " + attacker.entry().username() + ".";
            damage = allowedDamage(damage, cause);
            if (damage == 0 || !settings.timely(sent, System.nanoTime())
                    || sourceEpoch != source.locationEpoch || victimEpoch != locationEpoch
                    || !buildingReady() || awaitingTeleport || source.transport.isClosed()
                    || attackingPlayer.closed() || attackingPlayer.selectedSlot() != attacker.equipment().hotbarSlot()
                    || !weapon.equals(attackingPlayer.heldItem())
                    || !BedrockMelee.canHit(playerTracker.snapshotOf(source), playerSnapshot())) return;
            long tick = player.inputTick();
            long before = player.damageSequence();
            boolean killed = damagePlayer(damage, cause, tick, DamageKind.MELEE, attackingPlayer);
            if (killed || player != null && player.damageSequence() != before) {
                lastMeleeHitNanos = now;
                source.transport.execute(() -> {
                    if (source.locationEpoch == sourceEpoch && source.player == attackingPlayer)
                        source.onMeleeHit(attacker.equipment());
                });
                if (killed) return;
                setEating(null);
                igniteOnHit(80 * Math.clamp(EnchantmentRegistry.level(weapon, "fire_aspect"), 0, 2));
                double push = CombatSettings.current().meleePush(attacker.metadata().sprinting(),
                        EnchantmentRegistry.level(weapon, "knockback"));
                knockback(player.x() - current.position().x(), player.z() - current.position().z(), push, tick);
            }
        });
    }

    private void igniteOnHit(int duration) {
        if (duration <= 0 || effects.containsKey(SplashPotion.FIRE_RESISTANCE)
                || PlayerCollision.heatContact(currentWorld, player.x(), player.y() - BedrockProtocol.PLAYER_POSITION_OFFSET,
                player.z(), posture.height()) == HeatContact.WATER) return;
        if (burnTicks == 0) heatCooldown = BURN_DAMAGE_INTERVAL;
        burnTicks = Math.max(burnTicks, protectedBurnDuration(duration));
        if (updatePlayerActorData(lastActorData != null && lastActorData.sprinting(),
                BedrockPlayerMovement.breathing(player, posture))) publishPlayerState();
    }

    private void knockback(float dx, float dz, double push, long tick) {
        var settings = CombatSettings.current();
        double length = Math.hypot(dx, dz);
        double scale = length > 0 ? push / length : 0;
        float lift = player.onGround() ? settings.groundLift() : settings.airLift();
        if (lift == 0 && scale == 0) return;
        sendPacket(new SetActorMotionPacket(player.entityRuntimeId(), (float) (dx * scale), lift,
                (float) (dz * scale), tick), true);
    }

    void receiveMobStrike(long runtimeId) {
        transport.execute(() -> {
            if (transport.isClosed() || !buildingReady() || !player.takesSurvivalDamage()
                    || !mobView.sees(runtimeId)) return;
            long now = System.nanoTime();
            if (lastHostileHitNanos != 0 && now - lastHostileHitNanos < CombatSettings.current().hurtNanos()) return;
            var target = playerSnapshot().hostileTarget();
            var attacker = playerTracker.mobs().stream().filter(mob -> mob.runtimeId() == runtimeId
                    && MobManager.canStrike(mob, target)).findFirst().orElse(null);
            if (attacker == null) return;
            boolean dragon = attacker.species() == MobSpecies.ENDER_DRAGON;
            String cause = dragon ? " was slain by the Ender Dragon." : " was slain by a zombie.";
            int damage = allowedDamage(dragon ? 8 : 3, cause);
            if (damage == 0) return;
            long before = player.damageSequence();
            if (damagePlayer(damage, cause, player.inputTick(), DamageKind.MELEE, null, runtimeId)) return;
            if (player != null && player.damageSequence() != before) {
                lastHostileHitNanos = now;
                setEating(null);
            }
        });
    }

    void receiveExplosion(World world, float x, float y, float z, float power) {
        transport.execute(() -> {
            if (transport.isClosed() || !buildingReady() || currentWorld != world
                    || !player.takesSurvivalDamage() || !player.alive()) return;
            double dx = player.x() - x;
            double dy = player.y() - BedrockProtocol.PLAYER_POSITION_OFFSET + 0.9 - y;
            double dz = player.z() - z;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (distance >= power * 2 || !PlayerCollision.unobstructed(world, x, y, z,
                    player.x(), player.y() - BedrockProtocol.PLAYER_POSITION_OFFSET + 0.9, player.z())) return;
            int damage = Math.max(1, (int) Math.ceil((1 - distance / (power * 2)) * power * 5));
            if (damagePlayer(damage, " was blown up.", player.inputTick(), DamageKind.EXPLOSION, null)) return;
            double scale = distance > 0 ? (1 - distance / (power * 2)) / distance : 0;
            sendPacket(new SetActorMotionPacket(player.entityRuntimeId(), (float) (dx * scale),
                    (float) Math.max(0.2, dy * scale), (float) (dz * scale), player.inputTick()), true);
        });
    }

    void receiveProjectileHit(World world, long shooterId, int damage) {
        receiveProjectileHit(world, shooterId, damage, 0, 0, 0, false);
    }

    void receiveProjectileHit(World world, long shooterId, int damage, float vx, float vz, int punch, boolean flame) {
        long sent = System.nanoTime();
        long victimEpoch = locationEpoch;
        transport.execute(() -> {
            if (transport.isClosed() || !buildingReady() || currentWorld != world || !player.alive()
                    || player.entityRuntimeId() == shooterId || !pvpEnabled()) return;
            var source = playerTracker == null ? null : playerTracker.shooter(world, shooterId);
            var shooter = source == null ? null : source.player;
            if (shooter == null || !shooter.alive() || shooter.closed() || !player.takesSurvivalDamage()) return;
            long now = System.nanoTime();
            var settings = CombatSettings.current();
            if (!settings.timely(sent, now) || victimEpoch != locationEpoch) return;
            if (lastArrowHitNanos != 0 && now - lastArrowHitNanos < settings.arrowHurtNanos()) return;
            int allowed = allowedPvPDamage(shooter, settings.pvpDamage(damage, true), true);
            if (allowed <= 0) return;
            long before = player.damageSequence();
            if (damagePlayer(allowed, " was shot.", player.inputTick(), DamageKind.PROJECTILE, shooter)) return;
            if (player == null || player.damageSequence() == before) return;
            lastArrowHitNanos = now;
            setEating(null);
            if (flame) igniteOnHit(100);
            double push = settings.arrowPush() + settings.enchantBonus() * Math.clamp(punch, 0, 2);
            if (push > 0) knockback(vx, vz, push, player.inputTick());
        });
    }

    private int allowedPvPDamage(SteorraPlayer attacker, int damage, boolean projectile) {
        if (eventBus == null || damage <= 0) return damage;
        var event = new PlayerPvPDamageEvent(attacker, player, currentWorld, damage, projectile);
        eventBus.call(event);
        return event.isCancelled() ? 0 : event.damage();
    }

    private static boolean pvpEnabled() {
        Server server = Server.getInstance();
        return server == null || server.isPvpEnabled();
    }

    private int triggeredThorns(SurvivalSlots equipped) {
        int selected = -1;
        int count = 0;
        for (int slot = 0; slot < equipped.armor().size(); slot++) {
            int level = Math.clamp(EnchantmentRegistry.level(equipped.armor().get(slot), "thorns"), 0, 3);
            if (level > 0 && combatRandom.nextFloat() < 0.15F * level && combatRandom.nextInt(++count) == 0)
                selected = slot;
        }
        return selected;
    }

    private void receiveThorns(SteorraPlayer expected, SteorraPlayer defender, World world, int amount) {
        transport.execute(() -> {
            if (transport.isClosed() || !buildingReady() || player != expected || currentWorld != world
                    || !player.alive() || !player.takesSurvivalDamage() || !pvpEnabled()
                    || defender.closed() || defender.world() != world) return;
            int allowed = allowedPvPDamage(defender, amount, false);
            damagePlayer(allowed, " was killed by thorns.", player.inputTick(), DamageKind.THORNS, defender);
        });
    }

    private boolean damagePlayer(int amount, String cause, long tick) {
        return damagePlayer(amount, cause, tick, DamageKind.OTHER, null);
    }

    private int allowedDamage(int amount, String cause) {
        if (amount <= 0 || eventBus == null) return amount;
        var damage = new PlayerDamageEvent(player, amount, cause);
        eventBus.call(damage);
        return damage.isCancelled() ? 0 : damage.damage();
    }

    private boolean damagePlayer(int amount, String cause, long tick, DamageKind kind, SteorraPlayer attacker) {
        return damagePlayer(amount, cause, tick, kind, attacker, 0);
    }

    private boolean damagePlayer(int amount, String cause, long tick, DamageKind kind, SteorraPlayer attacker, long mobId) {
        final var victim = player;
        if (amount <= 0 || victim == null || !victim.alive() || !victim.takesSurvivalDamage()) return false;

        if (kind != DamageKind.MELEE) amount = allowedDamage(amount, cause);
        if (amount <= 0) return false;
        var equipped = victim.survivalSlots();
        int protection = kind.usesArmor() ? equipped.protection() : 0;
        int reduced = Math.max(1, (int) ((long) amount * (25 - protection) / 25));
        int damage = EnchantmentRegistry.global().damageTaken(equipped.armor(), cause, reduced, kind);
        if (damage <= 0) return false;
        int thorns = (attacker != null || mobId != 0) && (kind == DamageKind.MELEE || kind == DamageKind.PROJECTILE)
                ? triggeredThorns(equipped) : -1;
        var worn = protection == 0 ? equipped : equipped.wearArmor(Math.max(1, amount / 4), thorns);
        synchronized (victim) {
            if (victim != player) return false;
            if (kind == DamageKind.POISON) damage = Math.min(damage, victim.health() - 1);
            if (victim.survivalSlots() != equipped || !victim.damage(damage)) return false;
            if (worn != equipped) victim.setSurvivalSlots(worn);
        }
        if (worn != equipped) {
            sendArmorInventory();
            sendPacket(armorEquipment(), true);
            publishPlayerState();
        }
        player.exert(0.1F);
        if (attacker != null && eventBus != null)
            eventBus.call(new PlayerPvPHitEvent(attacker, player, kind == DamageKind.PROJECTILE || kind == DamageKind.MAGIC));
        if (thorns >= 0 && playerTracker != null) {
            int reflected = 1 + combatRandom.nextInt(4);
            if (mobId != 0) {
                playerTracker.reflectThorns(playerSnapshot(), mobId, reflected, storage);
            } else {
                var target = playerTracker.shooter(currentWorld, attacker.entityRuntimeId());
                if (target != null) target.receiveThorns(attacker, player, currentWorld, reflected);
            }
        }
        boolean dead = !player.alive();
        sendVitals(tick, false);
        var event = new ActorEventPacket(player.entityRuntimeId(),
                dead ? ActorEventPacket.Type.DEATH : ActorEventPacket.Type.HURT);
        sendPacket(event, true);
        if (playerTracker != null) playerTracker.relayVitalEvent(currentWorld, this, event);
        if (dead) {
            if (playerTracker != null) playerTracker.clearHook(this);
            LOCATION_EPOCH.incrementAndGet(this);
            for (var effect : effects.values()) {
                var potion = effect.visible();
                sendPacket(new MobEffectPacket(player.entityRuntimeId(), MobEffectPacket.REMOVE, potion.effect,
                        potion.amplifier, 0, tick), true);
            }
            effects.clear();
            var server = Server.getInstance();
            var death = new PlayerDeathEvent(player, cause, server == null || server.isKeepInventoryEnabled());
            if (eventBus != null) eventBus.call(death);
            if (death.shouldDropInventory()) dropDeathLoot();
            burnTicks = 0;
            heatCooldown = 0;
            setEating(null);
            setDrawingBow(null);
            updatePlayerActorData(false, BedrockPlayerMovement.breathing(player, posture));
            closeActiveInventory();
            blockBreakProcessor.reset(currentWorld);
            fallTracker.reset();
            awaitingTeleport = false;
            if (death.disconnectMessage() != null) {
                disconnect(death.disconnectMessage());
                return true;
            }
            pendingRespawn = player.spawnPosition();
            respawnReadySent = false;
            sendRespawnPosition(RespawnPacket.SEARCHING_FOR_SPAWN);
            sendPacket(new DeathInfoPacket(player.username() + cause), true);
            publishPlayerState();
        }
        return dead;
    }

    private void dropDeathLoot() {
        if (storage == null || !storage.dropDeathLoot(player, player.y() - BedrockProtocol.PLAYER_POSITION_OFFSET)) return;
        var server = Server.getInstance();
        if (server != null && server.getPlayerManager() != null) server.getPlayerManager().savePlayer(player);
    }

    void logout(SteorraPlayer expected, java.util.function.BooleanSupplier guard, CompletableFuture<Boolean> result) {
        transport.execute(() -> {
            try {
                if (result.isDone() || transport.isClosed() || disconnecting || player != expected
                        || !buildingReady() || awaitingTeleport || !guard.getAsBoolean()) {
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

    private void disconnect(String message) {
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

    private void sendRespawnPosition(int respawnState) {
        sendPacket(new RespawnPacket(pendingRespawn.x(), pendingRespawn.y(), pendingRespawn.z(),
                respawnState, player.entityRuntimeId()), true);
    }

    private void closeActiveInventory() {
        if (pluginScreen instanceof PluginScreen.Form) finishScreen(-1);
        setEating(null);
        if (openContainer != null) closeBlockInventory(true);
        if (playerInventoryOpen) {
            if (eventBus != null) eventBus.call(new InventoryCloseEvent(player, currentWorld,
                    new BlockPosition((int) Math.floor(player.x()),
                            (int) Math.floor(player.y() - BedrockProtocol.PLAYER_POSITION_OFFSET),
                            (int) Math.floor(player.z())), "PLAYER"));
            sendPacket(new BedrockInventory.CloseContainer(BedrockInventory.PLAYER_INVENTORY,
                    BedrockInventory.INVENTORY_WINDOW_TYPE, true), true);
            playerInventoryOpen = false;
            settleWindow(2, true);
        }
    }

    private void moveToWorldSpawn(long tick, boolean respawning) {
        moveToDestination(tick, respawning, null);
    }

    private void moveToDestination(long tick, boolean respawning, PlayerLocation target) {
        setEating(null);
        setDrawingBow(null);
        if (playerTracker != null) playerTracker.clearHook(this);
        LOCATION_EPOCH.incrementAndGet(this);
        if (respawning) {
            effects.clear();
            lastMeleeHitNanos = lastArrowHitNanos = lastHostileHitNanos = System.nanoTime();
            lastMeleeAttemptNanos = 0;
        }
        nextNutritionNanos = 0;
        blockBreakProcessor.reset(currentWorld);
        fallTracker.reset();
        if (target == null) {
            player.moveToWorld(currentWorld);
            player.updateInput(player.x(), player.y(), player.z(), player.pitch(), player.yaw(), player.headYaw(),
                    player.onGround(), tick);
        } else {
            player.updateInput(target.x(), target.y(), target.z(), target.pitch(), target.yaw(), target.yaw(), true, tick);
        }
        posture = Posture.STANDING;
        air = PlayerActorDataPacket.MAX_AIR;
        respirationTicks = 0;
        drowningTicks = 0;
        contactCooldown = 0;
        if (respawning) {
            burnTicks = 0;
            heatCooldown = 0;
        }
        lastActorData = null;
        descendingSince = 0;
        sprintReset = false;
        lastPlayerAuthInput = null;
        lastCorrectionNanos = 0;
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
            sendVitals(tick, true);
            if (blockRuntimeIds != null) {
                sendBuildingInventory(true);
                sendArmorInventory();
                sendCursor(player.activeInventory());
            }
        }
        sendTeleport(tick);
        if (respawning && eventBus != null)
            eventBus.call(new PlayerRespawnEvent(player, new PlayerLocation(currentWorld,
                    player.x(), player.y(), player.z(), player.yaw(), player.pitch())));
        updatePlayerActorData(false, BedrockPlayerMovement.breathing(player, posture));
        updateChunkView(SPAWN_CHUNK_RADIUS);
    }

    private boolean handleFishing(BedrockInventory.ItemUse use, float yaw, float pitch) {
        if (use.item().itemId() != ItemRegistry.FISHING_ROD_ID) return false;
        if (playerTracker == null || storage == null || !canUseInventory() || !player.alive()
                || awaitingTeleport || openContainer != null || playerInventoryOpen
                || use.hand() != BedrockInventory.ItemUse.MAIN_HAND || use.slot() != player.selectedSlot()) return true;
        var before = player.inventory();
        var held = before.held();
        var actual = BedrockBuilding.stack(currentWorld, held, blockRuntimeIds);
        if (actual.itemId() != use.item().itemId() || actual.metadata() != use.item().metadata()
                || use.item().count() != 1) {
            sendBuildingInventory(false);
            return true;
        }
        long now = System.nanoTime();
        if (lastRodUse != 0 && now - lastRodUse < 100_000_000L) return true;
        lastRodUse = now;
        publishPlayerState();
        var caught = playerTracker.useRod(this, yaw, pitch);
        if (caught == null) return true;
        int mode = player.gameMode();
        var contents = mode == 1 ? before.contents() : before.contents().withSlot(use.slot(), held.wear(1));
        var result = contents.insert(caught.loot());
        if (player.commitInventory(before, mode, result.inventory(), before.equipment())) {
            if (result.remainder().count() > 0)
                storage.drop(result.remainder(), player.x(), player.y() - BedrockProtocol.PLAYER_POSITION_OFFSET + 0.15F, player.z());
            if (player.takesSurvivalDamage()) dropExperienceAtPlayer(1);
            publishPlayerState();
        }
        sendBuildingInventory(false);
        return true;
    }

    private boolean handleThrow(BedrockInventory.ItemUse use, float yaw, float pitch) {
        int id = use.item().itemId();
        if (id != ItemRegistry.ENDER_PEARL_ID && id != ItemRegistry.SPLASH_POTION_ID) return false;
        if (playerTracker == null || !canUseInventory() || awaitingTeleport || openContainer != null
                || playerInventoryOpen || use.hand() != BedrockInventory.ItemUse.MAIN_HAND
                || use.slot() != player.selectedSlot()) {
            sendBuildingInventory(false);
            return true;
        }
        var before = player.inventory();
        int mode = player.gameMode();
        var held = before.contents().slots().get(use.slot());
        var actual = BedrockBuilding.stack(currentWorld, held, blockRuntimeIds);
        long now = System.nanoTime();
        if (actual.itemId() != id || actual.metadata() != use.item().metadata() || use.item().count() <= 0
                || lastThrowNanos != 0 && now - lastThrowNanos < 50_000_000L) {
            sendBuildingInventory(false);
            return true;
        }
        if (eventBus != null) {
            var attempt = new PlayerThrowEvent(player, id, false);
            eventBus.call(attempt);
            if (attempt.isCancelled()) {
                sendBuildingInventory(false);
                return true;
            }
        }
        var next = mode == 1 ? before.contents()
                : before.contents().withSlot(use.slot(), held.withCount(held.count() - 1));
        var potion = id == ItemRegistry.SPLASH_POTION_ID ? SplashPotion.from(held.metadata()) : null;
        if (playerTracker.launch(currentWorld, player, potion, locationEpoch, yaw, pitch,
                () -> player.commitInventory(before, mode, next, before.equipment()))) {
            lastThrowNanos = now;
            if (eventBus != null) eventBus.call(new PlayerThrowEvent(player, id, true));
            publishPlayerState();
        }
        sendBuildingInventory(false);
        return true;
    }

    void landPearl(BedrockPlayerTracker.Projectile shot, float x, float y, float z) {
        transport.execute(() -> {
            if (!buildingReady() || disconnecting || currentWorld != shot.world() || shot.epoch() != locationEpoch
                    || player.entityRuntimeId() != shot.ownerId() || awaitingTeleport) return;
            int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
            if (currentWorld.loadedChunk(bx >> 4, bz >> 4).isEmpty()) return;
            for (int offset = 0; offset <= 2; offset++) {
                var feet = new BlockPosition(bx, (int) Math.floor(y) - offset, bz);
                if (feet.y() <= currentWorld.settings().minY()
                        || PlayerCollision.collides(currentWorld, bx + 0.5, feet.y(), bz + 0.5, 0.9F)) return;
                if (!PlayerCollision.safeLanding(currentWorld, feet)) continue;
                var result = new CompletableFuture<Boolean>();
                result.thenAccept(moved -> {
                    if (moved && player.takesSurvivalDamage())
                        damagePlayer(5, " died using an ender pearl.", player.inputTick(), DamageKind.FALL, null);
                });
                teleport(player, currentWorld, feet, () -> shot.epoch() == locationEpoch && player.alive(), result);
                return;
            }
        });
    }

    void splash(BedrockPlayerTracker.Projectile shot, float x, float y, float z, boolean direct) {
        transport.execute(() -> {
            if (!buildingReady() || disconnecting || currentWorld != shot.world()) return;
            var potion = shot.potion();
            sendPacket(new LevelEventPacket(LevelEventPacket.POTION_SPLASH, x, y, z, potion.color), true);
            if (!player.takesSurvivalDamage()) return;
            double dx = x - player.x(), dz = z - player.z();
            double feet = player.y() - BedrockProtocol.PLAYER_POSITION_OFFSET;
            double dy = Math.max(0, Math.max(feet - y, y - feet - posture.height()));
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (distance >= 4 || dy > 2) return;
            double intensity = direct ? 1 : 1 - distance / 4;
            if (potion.hostile()) {
                boolean instant = potion.ticks == 0;
                int damage = instant ? (int) Math.round((6 << potion.amplifier) * intensity) : 0;
                int duration = (int) Math.round(potion.ticks * intensity);
                if (instant ? damage <= 0 : duration <= 20) return;
                SteorraPlayer attacker = null;
                if (shot.ownerId() != player.entityRuntimeId()) {
                    if (!pvpEnabled() || playerTracker == null) return;
                    var owner = playerTracker.shooter(currentWorld, shot.ownerId());
                    if (owner == null) return;
                    attacker = owner.player;
                    if (attacker == null || attacker.closed() || !attacker.alive()) return;
                    if (eventBus != null) {
                        var event = new PlayerPvPDamageEvent(attacker, player, currentWorld, damage, true, potion);
                        eventBus.call(event);
                        if (event.isCancelled()) return;
                        damage = event.damage();
                    }
                }
                if (instant) damagePlayer(damage, " was killed by magic.", player.inputTick(), DamageKind.MAGIC, attacker);
                else extendEffect(potion, duration);
                return;
            }
            if (potion.family() == SplashPotion.HEALING) {
                if (player.heal((int) Math.round((4 << potion.amplifier) * intensity)))
                    sendVitals(player.inputTick(), false);
                return;
            }
            int ticks = (int) Math.round(potion.ticks * intensity);
            if (ticks > 20) extendEffect(potion, ticks);
        });
    }

    void applyEffect(SteorraPlayer expected, SplashPotion potion, int ticks) {
        transport.execute(() -> {
            if (!transport.isClosed() && !disconnecting && buildingReady() && player == expected
                    && player.takesSurvivalDamage()) extendEffect(potion, ticks);
        });
    }

    private int effectLevel(SplashPotion family) {
        var active = effects.get(family);
        return active == null ? 0 : active.visible().amplifier + 1;
    }

    private void extendEffect(SplashPotion potion, int ticks) {
        if (ticks <= 0 || potion.ticks == 0) return;
        var family = potion.family();
        var active = effects.computeIfAbsent(family, ActivePotion::new);
        boolean added = active.remaining() == 0;
        if (!active.extend(potion, ticks)) return;
        if (family == SplashPotion.POISON && added) poisonTicks = 0;
        if (family == SplashPotion.REGENERATION && added) regenerationTicks = 0;
        if (family == SplashPotion.FIRE_RESISTANCE) burnTicks = 0;
        sendEffect(active.visible(), added ? MobEffectPacket.ADD : MobEffectPacket.UPDATE, ticks);
    }

    private void tickEffects() {
        if (effects.isEmpty()) return;
        boolean poison = false;
        for (var it = effects.values().iterator(); it.hasNext();) {
            var active = it.next();
            var potion = active.visible();
            if (potion.family() == SplashPotion.REGENERATION
                    && ++regenerationTicks % (50 >> potion.amplifier) == 0 && player.heal(1))
                sendVitals(player.inputTick(), false);
            if (potion.family() == SplashPotion.POISON)
                poison = ++poisonTicks % (25 >> potion.amplifier) == 0;
            active.tick();
            if (active.remaining() == 0) {
                it.remove();
                sendEffect(potion, MobEffectPacket.REMOVE, 0);
            } else if (active.visible() != potion) {
                sendEffect(active.visible(), MobEffectPacket.UPDATE, active.remaining());
            }
        }
        if (poison && player.health() > 1)
            damagePlayer(1, " was poisoned.", player.inputTick(), DamageKind.POISON, null);
    }

    private void sendEffect(SplashPotion potion, int operation, int ticks) {
        sendPacket(new MobEffectPacket(player.entityRuntimeId(), operation, potion.effect,
                potion.amplifier, ticks, player.inputTick()), true);
        if (potion.family() == SplashPotion.SWIFTNESS || potion.family() == SplashPotion.SLOWNESS)
            sendVitals(player.inputTick(), true);
    }

    void handleFoodUse(BedrockInventory.ItemUse use, long now) {
        int slot = use.slot();
        if (!buildingReady() || !player.takesSurvivalDamage() || openContainer != null || playerInventoryOpen
                || use.hand() != BedrockInventory.ItemUse.MAIN_HAND || !BuildingHotbar.validSlot(slot)
                || slot != player.selectedSlot()) return;
        var held = player.survivalInventory().slots().get(slot);
        if (held.count() == 0) return;
        var material = ItemRegistry.MATERIALS.get(held.materialIndex());
        boolean drink = material.itemId() == ItemRegistry.POTION_ID;
        if (use.item().itemId() != material.itemId()) return;
        if (drink) {
            int id = Brewing.variant(held.metadata());
            if (id < 0 || id != use.item().metadata() || !held.equals(Brewing.drink(id))) return;
        } else if (!material.edible() || player.hunger().food() == PlayerHunger.MAX_FOOD) return;
        if (eating == null || eating.slot() != slot || !eating.stack().sameKind(held)
                || now - eating.started() > FOOD_USE_TIMEOUT) {
            setEating(new Eating(slot, held, now));
            return;
        }
        long duration = material.identifier().equals("minecraft:dried_kelp") ? TimeUnit.MILLISECONDS.toNanos(700) : FOOD_USE_TIME;
        if (now - eating.started() < duration) return;
        setEating(null);
        if (eventBus != null) {
            var consume = new ItemConsumeEvent(player, held.withCount(1));
            eventBus.call(consume);
            if (consume.isCancelled() || player.selectedSlot() != slot || !held.equals(player.heldItem())) {
                sendBuildingInventory(false);
                sendVitals(player.inputTick(), false);
                return;
            }
        }
        if (drink) {
            var inventory = player.inventory();
            var bottle = new BuildingInventory.Stack(ItemRegistry.materialIndex(Brewing.BOTTLE), 1);
            if (inventory.selectedSlot() != slot || !held.equals(inventory.held())
                    || !player.commitWorkstation(inventory, inventory.contents().withSlot(slot, bottle), 0)) return;
            sendPacket(new BedrockInventory.FinishedEating(material.itemId()), true);
            sendBuildingInventory(false);
            publishPlayerState();
            var effect = SplashPotion.byVariant(Brewing.variant(held.metadata()));
            if (effect == null) return;
            if (effect.family() == SplashPotion.HEALING) {
                if (player.heal(4 << effect.amplifier)) sendVitals(player.inputTick(), false);
            } else if (effect.family() == SplashPotion.HARMING) {
                damagePlayer(6 << effect.amplifier, " was killed by magic.", player.inputTick(), DamageKind.MAGIC, null);
            } else {
                extendEffect(effect, effect.ticks * 4 / 3);
            }
            return;
        }
        if (player.eatSelectedFood(slot, material.itemId())) {
            sendPacket(new BedrockInventory.FinishedEating(material.itemId()), true);
            sendBuildingInventory(false);
            sendVitals(player.inputTick(), false);
            publishPlayerState();
        }
    }

    void startBowUse(BedrockInventory.ItemUse use, long now) {
        if (!buildingReady() || playerTracker == null || !player.alive()
                || use.hand() != BedrockInventory.ItemUse.MAIN_HAND || !BuildingHotbar.validSlot(use.slot())
                || player.selectedSlot() != use.slot() || !canBuild()) return;
        var held = BedrockBuilding.stack(player, use.slot(), blockRuntimeIds);
        if (held.itemId() != ItemRegistry.BOW_ITEM_ID) return;
        if (player.gameMode() != 1 && arrowSlot() < 0) return;
        if (drawingBow == null || drawingBow.slot() != use.slot()) {
            setDrawingBow(new BowDraw(use.slot(), now, player.heldItem()));
        }
    }

    void releaseBow(BedrockInventory.ItemRelease release, long now) {
        var draw = drawingBow;
        if (draw == null || release.hand() != BedrockInventory.ItemUse.MAIN_HAND
                || release.slot() != draw.slot()) return;
        setDrawingBow(null);
        if (!buildingReady() || !player.alive() || !canBuild()
                || player.selectedSlot() != draw.slot() || !player.heldItem().equals(draw.item())
                || BedrockBuilding.stack(player, draw.slot(), blockRuntimeIds).itemId() != ItemRegistry.BOW_ITEM_ID) return;
        float ticks = Math.max(0, now - draw.started()) / 50_000_000.0F;
        float fraction = ticks / 20.0F;
        float force = Math.min(1.0F, (fraction * fraction + 2 * fraction) / 3.0F);
        if (force < 0.1F) return;
        int ammoSlot = player.gameMode() == 1 ? -1 : arrowSlot();
        if (player.gameMode() != 1 && ammoSlot < 0) return;
        float speed = 3.0F * force;
        double yaw = Math.toRadians(player.yaw());
        double pitch = Math.toRadians(player.pitch());
        float vx = (float) (-Math.sin(yaw) * Math.cos(pitch) * speed);
        float vy = (float) (-Math.sin(pitch) * speed);
        float vz = (float) (Math.cos(yaw) * Math.cos(pitch) * speed);
        var bow = player.activeInventory().slots().get(draw.slot());
        int power = EnchantmentRegistry.level(bow, "power");
        long arrowId = playerTracker.shootArrow(currentWorld, player.entityRuntimeId(), player.x(),
                player.y() - BedrockProtocol.PLAYER_POSITION_OFFSET + 1.5F, player.z(),
                vx, vy, vz, Math.max(1, Math.round(2 + 4 * force) + power),
                EnchantmentRegistry.level(bow, "punch"), EnchantmentRegistry.level(bow, "flame") > 0);
        if (arrowId == 0) return;
        if (ammoSlot >= 0) {
            var inventory = player.survivalInventory();
            var arrow = inventory.slots().get(ammoSlot);
            if (EnchantmentRegistry.level(bow, "infinity") == 0)
                player.setSurvivalInventory(inventory.withSlot(ammoSlot, arrow.withCount(arrow.count() - 1)));
            player.wearSelectedDurableItem();
        }
        sendBuildingInventory(false);
        updatePlayerActorData(false, BedrockPlayerMovement.breathing(player, posture));
        publishPlayerState();
    }

    private int arrowSlot() {
        int material = ItemRegistry.materialIndex("minecraft:arrow");
        var slots = player.survivalInventory().slots();
        for (int slot = 0; slot < slots.size(); slot++) {
            if (slots.get(slot).materialIndex() == material && slots.get(slot).count() > 0) return slot;
        }
        return -1;
    }

    private void setDrawingBow(BowDraw next) {
        if (drawingBow == next) return;
        drawingBow = next;
        if (player != null && player.initialized()) {
            updatePlayerActorData(false, BedrockPlayerMovement.breathing(player, posture));
            publishPlayerState();
        }
    }

    private void setEating(Eating next) {
        if (eating == next) return;
        eating = next;
        if (player != null && player.initialized()) {
            updatePlayerActorData(lastActorData != null && lastActorData.sprinting(),
                    BedrockPlayerMovement.breathing(player, posture));
            publishPlayerState();
        }
    }

    private void exertAndSync(float cost) {
        var before = player.hunger();
        player.exert(cost);
        var after = player.hunger();
        if (before.food() != after.food() || before.saturation() != after.saturation()) {
            sendVitals(player.inputTick(), false);
        }
    }

    private void updateHunger(float runningCost, float jumpCost) {
        if (!player.takesSurvivalDamage()) return;
        long now = System.nanoTime();
        if (eating != null && now - eating.started() > FOOD_USE_TIMEOUT) setEating(null);
        var before = player.hunger();
        player.exert(runningCost + jumpCost);
        var after = player.hunger();
        int health = player.health();
        boolean regenerate = currentWorld.rules().naturalRegeneration() && after.food() >= 18 && health < SteorraPlayer.MAX_HEALTH;
        boolean starving = after.food() == 0 && health > 1;
        if (!regenerate && !starving) nextNutritionNanos = 0;
        else if (nextNutritionNanos == 0) nextNutritionNanos = now + NUTRITION_INTERVAL;
        else if (now - nextNutritionNanos >= 0) {
            nextNutritionNanos = now + NUTRITION_INTERVAL;
            if (starving) {
                damagePlayer(1, " starved.", player.inputTick(), DamageKind.STARVATION, null);
                return;
            }
            var heal = new PlayerHealEvent(player, 1, "food");
            if (eventBus != null) eventBus.call(heal);
            if (!heal.isCancelled()) player.regenerateFromFood();
        }
        if (before.food() != after.food() || before.saturation() != after.saturation() || health != player.health()) {
            sendVitals(player.inputTick(), false);
        }
    }

    private void sendVitals(long tick, boolean includeMovement) {
        sendPacket(new PlayerAttributesPacket(player.entityRuntimeId(), tick, player.health(), player.hunger(), includeMovement,
                (0.1F + 0.02F * effectLevel(SplashPotion.SWIFTNESS))
                        * (1F - 0.15F * effectLevel(SplashPotion.SLOWNESS))),
                true);
        if (includeMovement) sendExperience(tick);
    }

    private void sendExperience(long tick) {
        sendPacket(new PlayerExperiencePacket(player.entityRuntimeId(), tick, player.experience()), true);
    }

    private record Eating(int slot, BuildingInventory.Stack stack, long started) {}
    private record BowDraw(int slot, long started, BuildingInventory.Stack item) {}

    private boolean acknowledgesTeleport(PlayerAuthInputPacket input) {
        double dx = input.positionX() - player.x();
        double dy = input.positionY() - player.y();
        double dz = input.positionZ() - player.z();
        double distanceSquared = dx * dx + dy * dy + dz * dz;
        if (distanceSquared <= 1 || distanceSquared <= 9
                && input.hasInputFlag(PlayerAuthInputPacket.FLAG_HANDLED_TELEPORT)) {
            awaitingTeleport = false;
            return true;
        }
        if (System.nanoTime() - lastTeleportNanos >= TELEPORT_RETRY_INTERVAL) sendTeleport(input.inputTick());
        return false;
    }

    private void sendTeleport(long tick) {
        awaitingTeleport = true;
        lastTeleportNanos = System.nanoTime();
        sendPacket(new MovePlayerPacket(
                player.entityRuntimeId(),
                player.x(),
                player.y(),
                player.z(),
                player.pitch(),
                player.yaw(),
                player.headYaw(),
                MovePlayerPacket.PositionMode.TELEPORT,
                player.onGround(),
                0L,
                new MovePlayerPacket.TeleportData(0, 0),
                tick
        ), true);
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
        System.out.println("[Bedrock] Sent empty ResourcePackStack");
    }

    public void sendPacket(BedrockPacket packet, boolean compressed) {
        if (compressed && !compressionEnabled) {
            throw new IllegalStateException("Cannot send a compressed Bedrock packet before NetworkSettings");
        }
        sendBatch(BedrockBatch.encode(packet, compressed));
    }

    private void sendBatch(byte[] transportBody) {
        if (encryption != null) {
            transportBody = encryption.encrypt(transportBody);
        }

        transport.sendBatch(transportBody);
    }
}
