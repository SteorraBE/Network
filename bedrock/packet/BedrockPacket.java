package com.jaiden.steorra.core.network.bedrock.packet;

public sealed interface BedrockPacket permits ClientRequests, PlayerNameTagPacket, MobEffectPacket, AddActorPacket, AddPlayerPacket, AnimatePacket, AvailableActorIdentifiersPacket, BiomeDefinitionListPacket,
        BedrockCommands.Available, BedrockCommands.Request, UpdatePlayerGameTypePacket,
        BedrockScoreboard.Display, BedrockScoreboard.Scores, BedrockScoreboard.Remove,
        BedrockForms.Request, BedrockForms.Response, BedrockForms.SettingsRequest, BedrockForms.SettingsResponse,
        MoveActorAbsolutePacket,
        BedrockInventory.EnchantOptions, BedrockInventory.AnvilDamage,
        BedrockInventory.Content, BedrockInventory.CreativeContent, BedrockInventory.Abilities, BedrockInventory.CursorItem,
        BedrockInventory.CraftingData, BedrockInventory.ScreenOptions, BedrockInventory.ArmorEquipment,
        BedrockInventory.FurnaceOptions, BedrockInventory.ArmorVisibility, BedrockInventory.ItemCooldown,
        BedrockInventory.FurnaceProperty, BedrockInventory.UiItem,
        BedrockInventory.FinishedEating, BedrockInventory.Attack, BedrockInventory.ActorUse, BedrockInventory.HotbarItem,
        BedrockInventory.CloseContainer, BedrockInventory.OpenPlayerInventory, BedrockInventory.Equipment, BedrockInventory.ItemRegistry,
        BedrockInventory.ChestData, BedrockInventory.FurnaceData, BedrockInventory.HopperData, BedrockInventory.SignData, BedrockInventory.AddItem, BedrockInventory.TakeItem,
        BedrockInventory.CursorDrag, BedrockInventory.Selection, BedrockInventory.Transaction,
        ChangeDimensionPacket, ChunkRadiusUpdatedPacket, CorrectPlayerMovePredictionPacket, InteractPacket, JigsawStructureDataPacket, LevelChunkPacket, LevelEventPacket, LoginPacket, MovePlayerPacket, NetworkChunkPublisherUpdatePacket,
        NetworkSettingsPacket, NetworkStackLatencyPacket, PacketViolationWarningPacket, PlayStatusPacket, PlayerActionPacket, PlayerActorDataPacket,
        ClientMovementPredictionSyncPacket, PlayerAuthInputPacket, PlayerListPacket, PlayerAttributesPacket, PlayerExperiencePacket,
        ActorHealthPacket, ActorEventPacket, PassiveActorDataPacket, DeathInfoPacket, DisconnectPacket,
        RemoveActorPacket, RequestChunkRadiusPacket, RequestNetworkSettingsPacket,
        PlayerSkinPacket, LevelSoundEventPacket, StackPackets.Requests, StackPackets.Responses,
        ClientCacheStatusPacket, BlockPickRequestPacket, RequestAbilityPacket, EmotePacket, EmoteListPacket,
        ResourcePackClientResponsePacket, ResourcePackStackPacket, ResourcePacksInfoPacket,
        ResourcePackDataInfoPacket, ResourcePackChunkRequestPacket, ResourcePackChunkDataPacket,
        RespawnPacket, ServerboundLoadingScreenPacket, ServerToClientHandshakePacket, SetActorLinkPacket, SetActorMotionPacket, SetCommandsEnabledPacket, SetDifficultyPacket,
        SetHealthPacket, SetLocalPlayerAsInitializedPacket, SetPlayerGameTypePacket, SetSpawnPositionPacket, SetTimePacket, StartGamePacket, TextPacket, UpdateBlockPacket, VoxelShapesPacket {
    int packetId();
}
