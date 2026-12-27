package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.api.nbt.CompoundTag;
import com.jaiden.steorra.api.nbt.NbtFormat;
import com.jaiden.steorra.api.nbt.NbtIo;
import com.jaiden.steorra.api.world.BlockPosition;
import com.jaiden.steorra.api.world.World;
import com.jaiden.steorra.api.world.WorldSettings;
import com.jaiden.steorra.core.Server;
import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

import java.util.Objects;
import java.util.UUID;

public record StartGamePacket(
        long uniqueEntityId,
        long runtimeEntityId,
        int playerGameType,
        float positionX,
        float positionY,
        float positionZ,
        float pitch,
        float yaw,
        LevelSettings settings,
        String levelId,
        String levelName,
        String templateContentIdentity,
        boolean trial,
        MovementSettings movementSettings,
        long currentTick,
        int enchantmentSeed,
        String multiplayerCorrelationId,
        boolean inventoriesServerAuthoritative,
        String serverVersion,
        byte[] playerPropertyDataNbt,
        long blockRegistryChecksum,
        UUID worldTemplateId,
        boolean clientSideGeneration,
        boolean blockNetworkIdsHashed,
        NetworkPermissions networkPermissions,
        Telemetry telemetry
) implements BedrockPacket {
    public StartGamePacket {
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(levelId, "levelId");
        Objects.requireNonNull(levelName, "levelName");
        Objects.requireNonNull(templateContentIdentity, "templateContentIdentity");
        Objects.requireNonNull(movementSettings, "movementSettings");
        Objects.requireNonNull(multiplayerCorrelationId, "multiplayerCorrelationId");
        Objects.requireNonNull(serverVersion, "serverVersion");
        Objects.requireNonNull(playerPropertyDataNbt, "playerPropertyDataNbt");
        Objects.requireNonNull(worldTemplateId, "worldTemplateId");
        Objects.requireNonNull(networkPermissions, "networkPermissions");
        Objects.requireNonNull(telemetry, "telemetry");
        playerPropertyDataNbt = playerPropertyDataNbt.clone();
    }

    @Override
    public byte[] playerPropertyDataNbt() {
        return playerPropertyDataNbt.clone();
    }

    public static StartGamePacket forWorld(World world) {
        return forWorld(world, 1L, 1L, 0L);
    }

    public static StartGamePacket forWorld(World world,
                                           long uniqueEntityId,
                                           long runtimeEntityId,
                                           long currentTick) {
        BlockPosition spawn = world.spawn();
        return forWorld(
                world,
                uniqueEntityId,
                runtimeEntityId,
                currentTick,
                0,
                spawn.x() + 0.5F,
                spawn.y() + BedrockProtocol.PLAYER_POSITION_OFFSET,
                spawn.z() + 0.5F,
                0.0F,
                0.0F
        );
    }

    public static StartGamePacket forWorld(World world,
                                           long uniqueEntityId,
                                           long runtimeEntityId,
                                           long currentTick,
                                           int gameMode,
                                           float positionX,
                                           float positionY,
                                           float positionZ,
                                           float pitch,
                                           float yaw) {
        Objects.requireNonNull(world, "world");
        if (uniqueEntityId <= 0 || runtimeEntityId <= 0) {
            throw new IllegalArgumentException("Entity IDs must be positive");
        }
        if (gameMode < 0 || gameMode > 6) throw new IllegalArgumentException("Invalid game mode " + gameMode);
        if (!Float.isFinite(positionX) || !Float.isFinite(positionY) || !Float.isFinite(positionZ)
                || !Float.isFinite(pitch) || !Float.isFinite(yaw)) {
            throw new IllegalArgumentException("Player position and rotation must be finite");
        }
        WorldSettings worldSettings = world.settings();
        return new StartGamePacket(
                uniqueEntityId,
                runtimeEntityId,
                gameMode,
                positionX,
                positionY,
                positionZ,
                pitch,
                yaw,
                LevelSettings.forWorld(worldSettings, world.rules().daylightCycle() ? -1 : world.dayTime(), world.weather()),
                world.id().toString(),
                world.name(),
                "",
                false,
                new MovementSettings(20, true),
                currentTick,
                0,
                "",
                false,
                "Steorra " + Server.VERSION,
                emptyNetworkCompound(),
                0L,
                new UUID(0L, 0L),
                false,
                true,
                new NetworkPermissions(false),
                new Telemetry("", "", world.id().toString(), "")
        );
    }

    public static StartGamePacket voidWorld() {
        return new StartGamePacket(
                1L,
                1L,
                0,
                0.5F,
                65.0F + BedrockProtocol.PLAYER_POSITION_OFFSET,
                0.5F,
                0.0F,
                0.0F,
                LevelSettings.voidWorld(),
                "steorra",
                "Steorra",
                "",
                false,
                new MovementSettings(20, true),
                0L,
                0,
                "",
                true,
                "Steorra dev",
                emptyNetworkCompound(),
                0L,
                new UUID(0L, 0L),
                false,
                true,
                new NetworkPermissions(false),
                new Telemetry("", "", "", "")
        );
    }

    private static byte[] emptyNetworkCompound() {
        return NbtIo.writeUnnamed(CompoundTag.empty(), NbtFormat.NETWORK);
    }

    @Override
    public int packetId() {
        return BedrockProtocol.START_GAME_PACKET;
    }

    public record LevelSettings(
            long seed,
            int spawnBiomeType,
            String customBiomeName,
            int dimensionId,
            int generatorId,
            int levelGameType,
            boolean hardcore,
            int difficulty,
            int spawnX,
            int spawnY,
            int spawnZ,
            boolean achievementsDisabled,
            int editorWorldType,
            boolean createdInEditor,
            boolean exportedFromEditor,
            int dayCycleStopTime,
            int educationEditionOffers,
            boolean educationFeaturesEnabled,
            String educationProductionId,
            float rainLevel,
            float lightningLevel,
            boolean platformLockedContentConfirmed,
            boolean multiplayerGame,
            boolean broadcastingToLan,
            int xboxLiveBroadcastMode,
            int platformBroadcastMode,
            boolean commandsEnabled,
            boolean texturePacksRequired,
            boolean experimentsPreviouslyToggled,
            boolean bonusChestEnabled,
            boolean startingWithMap,
            int defaultPlayerPermission,
            int serverChunkTickRange,
            boolean behaviorPackLocked,
            boolean resourcePackLocked,
            boolean fromLockedWorldTemplate,
            boolean usingMsaGamertagsOnly,
            boolean fromWorldTemplate,
            boolean worldTemplateOptionLocked,
            boolean onlySpawningV1Villagers,
            boolean disablingPersonas,
            boolean disablingCustomSkins,
            boolean emoteChatMuted,
            String vanillaVersion,
            int limitedWorldWidth,
            int limitedWorldHeight,
            boolean netherType,
            String educationSharedUriButtonName,
            String educationSharedUri,
            Boolean forceExperimentalGameplay,
            int chatRestrictionLevel,
            boolean disablingPlayerInteractions,
            int serverEditorConnectionPolicy,
            boolean allowAnonymousBlockDropsInEditorWorlds
    ) {
        public LevelSettings {
            Objects.requireNonNull(customBiomeName, "customBiomeName");
            Objects.requireNonNull(educationProductionId, "educationProductionId");
            Objects.requireNonNull(vanillaVersion, "vanillaVersion");
            Objects.requireNonNull(educationSharedUriButtonName, "educationSharedUriButtonName");
            Objects.requireNonNull(educationSharedUri, "educationSharedUri");
        }

        public static LevelSettings forWorld(WorldSettings world) {
            return forWorld(world, -1, World.Weather.CLEAR);
        }

        private static LevelSettings forWorld(WorldSettings world, int stopTime, World.Weather weather) {
            Objects.requireNonNull(world, "world");
            BlockPosition spawn = world.spawn();
            return new LevelSettings(
                    world.seed(),
                    0,
                    "",
                    world.dimensionId(),
                    1,
                    0,
                    false,
                    1,
                    spawn.x(),
                    spawn.y(),
                    spawn.z(),
                    true,
                    0,
                    false,
                    false,
                    stopTime,
                    0,
                    false,
                    "",
                    weather == World.Weather.CLEAR ? 0F : 1F,
                    weather == World.Weather.THUNDER ? 1F : 0F,
                    false,
                    true,
                    true,
                    0,
                    0,
                    true,
                    false,
                    false,
                    false,
                    false,
                    1,
                    4,
                    false,
                    false,
                    false,
                    false,
                    false,
                    false,
                    false,
                    false,
                    false,
                    false,
                    BedrockProtocol.MINECRAFT_VERSION,
                    0,
                    0,
                    false,
                    "",
                    "",
                    null,
                    0,
                    false,
                    0,
                    false
            );
        }

        public static LevelSettings voidWorld() {
            return new LevelSettings(
                    0L,
                    0,
                    "",
                    0,
                    1,
                    0,
                    false,
                    1,
                    0,
                    64,
                    0,
                    true,
                    0,
                    false,
                    false,
                    -1,
                    0,
                    false,
                    "",
                    0.0F,
                    0.0F,
                    false,
                    true,
                    true,
                    0,
                    0,
                    true,
                    false,
                    false,
                    false,
                    false,
                    1,
                    4,
                    false,
                    false,
                    false,
                    false,
                    false,
                    false,
                    false,
                    false,
                    false,
                    false,
                    BedrockProtocol.MINECRAFT_VERSION,
                    0,
                    0,
                    false,
                    "",
                    "",
                    null,
                    0,
                    false,
                    0,
                    false
            );
        }
    }

    public record MovementSettings(int rewindHistorySize, boolean serverAuthoritativeBlockBreaking) {}

    public record NetworkPermissions(boolean serverAuthoritativeSounds) {}

    public record Telemetry(String serverId, String scenarioId, String worldId, String ownerId) {
        public Telemetry {
            Objects.requireNonNull(serverId, "serverId");
            Objects.requireNonNull(scenarioId, "scenarioId");
            Objects.requireNonNull(worldId, "worldId");
            Objects.requireNonNull(ownerId, "ownerId");
        }
    }
}
