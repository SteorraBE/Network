package com.jaiden.steorra.core.network.bedrock.packet;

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
