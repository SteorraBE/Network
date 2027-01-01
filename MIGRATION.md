# Migration from Network 7a1ea6d and SteorraBE 8327da2

Both listeners constructed the same 1,600-line gameplay and protocol session. The
server injected both source trees. The packet switch depended on world constructors,
item catalogues, player statistics and plugin forms. The transport handlers queried
the server singleton. These edges become host callbacks, read-only views or packet
data. The existing handshake, retransmission, split buffer accounting,
WebRTC pacing, login checks and batch formats remain in use.

The library owns the standalone NBT types and immutable BlockPosition record
formerly in the server. They retain their package names for plugin compatibility.
The plugin API packaging includes those classes. The host retains its original
gameplay class names, access rules, events, item metadata and material catalogues.
Registry loading and world reads stay in the server. The wire serializers now
consume packet data, NBT, ChunkView and an ID mapping function. The old Maven
source injection and Qodana classpath generator are obsolete.

RakNetServer replaces the duplicate UDP bootstrap in Server. Both listeners
obtain sessions from the same host factory. NetworkPolicy is instance scoped.
The NetherNet provider is an opt-in artifact to isolate native dependencies.
RakNetFrame now owns its internal array and is package private. Callers should
send through ProtocolSession. The scheduling hook executeCombat is now named
executePromptly. The old chunk serializer names ending in 2169 lost that suffix.

| Original path | Destination |
| --- | --- |
| `bedrock/auth/BedrockAuthService.java` | Network |
| `bedrock/auth/BedrockIdentity.java` | Network |
| `bedrock/BedrockBatch.java` | Network |
| `bedrock/BedrockBinary.java` | Network |
| `bedrock/BedrockBuilding.java` | SteorraBE |
| `bedrock/BedrockCompression.java` | Network |
| `bedrock/BedrockFallTracker.java` | SteorraBE |
| `bedrock/BedrockItems.java` | SteorraBE |
| `bedrock/BedrockMelee.java` | SteorraBE |
| `bedrock/BedrockMobView.java` | SteorraBE |
| `bedrock/BedrockPlayerMovement.java` | SteorraBE |
| `bedrock/BedrockPlayerTracker.java` | SteorraBE |
| `bedrock/BedrockPlayerView.java` | SteorraBE |
| `bedrock/BedrockProtocol.java` | Network |
| `bedrock/BedrockSession.java` | Split into Network ProtocolSession and SteorraBE BedrockSession |
| `bedrock/BedrockSessionEvent.java` | SteorraBE |
| `bedrock/BedrockSidebar.java` | SteorraBE |
| `bedrock/BedrockTransport.java` | Network |
| `bedrock/BedrockVoidWorld.java` | Removed unused demo chunk and StartGame.voidWorld factories after confirming no callers. WorldPackets builds real world settings |
| `bedrock/ClientLatency.java` | SteorraBE |
| `bedrock/crypto/BedrockCrypto.java` | Network |
| `bedrock/crypto/BedrockEncryption.java` | Network |
| `bedrock/FishingHook.java` | SteorraBE |
| `bedrock/GameplayMetrics.java` | SteorraBE |
| `bedrock/InventoryClear.java` | SteorraBE |
| `bedrock/InventoryTransaction.java` | SteorraBE |
| `bedrock/MovementBudget.java` | SteorraBE |
| `bedrock/NativeItemPack.java` | SteorraBE |
| `bedrock/packet/ActorEventPacket.java` | Network |
| `bedrock/packet/ActorHealthPacket.java` | Network |
| `bedrock/packet/AddActorPacket.java` | Network |
| `bedrock/packet/AddPlayerPacket.java` | Network |
| `bedrock/packet/AnimatePacket.java` | Network |
| `bedrock/packet/AvailableActorIdentifiersPacket.java` | Network wire codec, SteorraBE data adapter |
| `bedrock/packet/BedrockCommands.java` | Network wire codec, SteorraBE data adapter |
| `bedrock/packet/BedrockForms.java` | Network wire codec, SteorraBE data adapter |
| `bedrock/packet/BedrockInventory.java` | Network |
| `bedrock/packet/BedrockInventoryCodec.java` | Network wire codec, SteorraBE data adapter |
| `bedrock/packet/BedrockPacket.java` | Network |
| `bedrock/packet/BedrockPacketCodec.java` | Network |
| `bedrock/packet/BedrockScoreboard.java` | Network |
| `bedrock/packet/BiomeDefinitionListPacket.java` | Network |
| `bedrock/packet/BlockPickRequestPacket.java` | Network |
| `bedrock/packet/ChangeDimensionPacket.java` | Network |
| `bedrock/packet/ChunkRadiusUpdatedPacket.java` | Network |
| `bedrock/packet/ClientCacheStatusPacket.java` | Network |
| `bedrock/packet/ClientMovementPredictionSyncPacket.java` | Network |
| `bedrock/packet/ClientRequests.java` | Network |
| `bedrock/packet/CorrectPlayerMovePredictionPacket.java` | Network |
| `bedrock/packet/CreativeGroup.java` | SteorraBE |
| `bedrock/packet/DeathInfoPacket.java` | Network |
| `bedrock/packet/DisconnectPacket.java` | Network |
| `bedrock/packet/EmoteListPacket.java` | Network |
| `bedrock/packet/EmotePacket.java` | Network |
| `bedrock/packet/InteractPacket.java` | Network |
| `bedrock/packet/JigsawStructureDataPacket.java` | Network |
| `bedrock/packet/LevelChunkPacket.java` | Network |
| `bedrock/packet/LevelEventPacket.java` | Network |
| `bedrock/packet/LevelSoundEventPacket.java` | Network |
| `bedrock/packet/LoginPacket.java` | Network |
| `bedrock/packet/MobEffectPacket.java` | Network |
| `bedrock/packet/MoveActorAbsolutePacket.java` | Network |
| `bedrock/packet/MovePlayerPacket.java` | Network |
| `bedrock/packet/NetworkChunkPublisherUpdatePacket.java` | Network |
| `bedrock/packet/NetworkSettingsPacket.java` | Network |
| `bedrock/packet/NetworkStackLatencyPacket.java` | Network |
| `bedrock/packet/PacketViolationWarningPacket.java` | Network |
| `bedrock/packet/PassiveActorDataPacket.java` | Network |
| `bedrock/packet/PlayerActionPacket.java` | Network |
| `bedrock/packet/PlayerActionType.java` | Network |
| `bedrock/packet/PlayerActorDataPacket.java` | Network |
| `bedrock/packet/PlayerAttributesPacket.java` | Network |
| `bedrock/packet/PlayerAuthInputPacket.java` | Network |
| `bedrock/packet/PlayerExperiencePacket.java` | Network |
| `bedrock/packet/PlayerListPacket.java` | Network |
| `bedrock/packet/PlayerNameTagPacket.java` | Network |
| `bedrock/packet/PlayerSkinPacket.java` | Network |
| `bedrock/packet/PlayStatusPacket.java` | Network |
| `bedrock/packet/RemoveActorPacket.java` | Network |
| `bedrock/packet/RequestAbilityPacket.java` | Network |
| `bedrock/packet/RequestChunkRadiusPacket.java` | Network |
| `bedrock/packet/RequestNetworkSettingsPacket.java` | Network |
| `bedrock/packet/ResourcePackChunkDataPacket.java` | Network |
| `bedrock/packet/ResourcePackChunkRequestPacket.java` | Network |
| `bedrock/packet/ResourcePackClientResponsePacket.java` | Network |
| `bedrock/packet/ResourcePackDataInfoPacket.java` | Network |
| `bedrock/packet/ResourcePacksInfoPacket.java` | Network |
| `bedrock/packet/ResourcePackStackPacket.java` | Network |
| `bedrock/packet/RespawnPacket.java` | Network |
| `bedrock/packet/ServerboundLoadingScreenPacket.java` | Network |
| `bedrock/packet/ServerToClientHandshakePacket.java` | Network |
| `bedrock/packet/SetActorLinkPacket.java` | Network |
| `bedrock/packet/SetActorMotionPacket.java` | Network |
| `bedrock/packet/SetCommandsEnabledPacket.java` | Network |
| `bedrock/packet/SetDifficultyPacket.java` | Network |
| `bedrock/packet/SetHealthPacket.java` | Network |
| `bedrock/packet/SetLocalPlayerAsInitializedPacket.java` | Network |
| `bedrock/packet/SetPlayerGameTypePacket.java` | Network |
| `bedrock/packet/SetSpawnPositionPacket.java` | Network |
| `bedrock/packet/SetTimePacket.java` | Network |
| `bedrock/packet/SkinPolicy.java` | Network |
| `bedrock/packet/StackPackets.java` | Network |
| `bedrock/packet/StartGamePacket.java` | Network wire codec, SteorraBE data adapter |
| `bedrock/packet/TextPacket.java` | Network |
| `bedrock/packet/UpdateBlockPacket.java` | Network |
| `bedrock/packet/UpdatePlayerGameTypePacket.java` | Network |
| `bedrock/packet/VoxelShapesPacket.java` | Network |
| `bedrock/ProjectileTrace.java` | SteorraBE |
| `bedrock/registry/BedrockBlockPaletteLoader.java` | SteorraBE |
| `bedrock/registry/BedrockBlockRuntimeRegistry.java` | SteorraBE |
| `bedrock/registry/BedrockBlockStateDefinition.java` | Network |
| `bedrock/registry/BedrockBlockStateNbtCodec.java` | Network |
| `bedrock/registry/BedrockVanillaBlockData.java` | SteorraBE |
| `bedrock/registry/CompiledPalette.java` | SteorraBE |
| `bedrock/SessionBuilding.java` | SteorraBE |
| `bedrock/SessionChunks.java` | SteorraBE |
| `bedrock/SessionClient.java` | SteorraBE |
| `bedrock/SessionCombat.java` | SteorraBE |
| `bedrock/SessionForms.java` | SteorraBE |
| `bedrock/SessionHazards.java` | SteorraBE |
| `bedrock/SessionInventory.java` | SteorraBE |
| `bedrock/SessionMovement.java` | SteorraBE |
| `bedrock/SessionProjectiles.java` | SteorraBE |
| `bedrock/SessionRequests.java` | SteorraBE |
| `bedrock/SessionStacks.java` | SteorraBE |
| `bedrock/SessionSurvival.java` | SteorraBE |
| `bedrock/SessionTracking.java` | SteorraBE |
| `bedrock/SessionTransaction.java` | SteorraBE |
| `bedrock/SessionTravel.java` | SteorraBE |
| `bedrock/SessionWorkstations.java` | SteorraBE |
| `bedrock/SignEditor.java` | SteorraBE |
| `bedrock/world/BedrockChunkPreparation.java` | SteorraBE |
| `bedrock/world/BedrockChunkSerializer2169.java` | Network |
| `bedrock/world/BedrockPalettedStorageSerializer2169.java` | Network |
| `nethernet/NetherNetServer.java` | Optional NetherNet provider |
| `nethernet/NetherNetSession.java` | Optional NetherNet provider |
| `NetworkCommands.java` | SteorraBE |
| `NetworkPolicy.java` | Network |
| `NetworkTraffic.java` | Network |
| `raknet/RakNetCodec.java` | Network |
| `raknet/RakNetFrame.java` | Network |
| `raknet/RakNetReliability.java` | Network |
| `raknet/RakNetSession.java` | Network |
| `RakNetConstants.java` | Network |
| `RakNetCookie.java` | Network |
| `RakNetInfo.java` | Network |
| `RakNetPacketHandler.java` | Network |
| `RakNetServer.java` | Network |
| `tests/AdmissionQueueTest.java` | Network |
| `tests/bedrock/auth/BedrockAuthServiceTest.java` | Network |
| `tests/bedrock/auth/LoginFixture.java` | Network |
| `tests/bedrock/BedrockSessionTest.java` | SteorraBE |
| `tests/bedrock/BuildingBlocksTest.java` | SteorraBE |
| `tests/bedrock/ClientPacketTest.java` | SteorraBE |
| `tests/bedrock/ClientRequestCodecTest.java` | Network |
| `tests/bedrock/CreativeGroupsTest.java` | SteorraBE |
| `tests/bedrock/DimensionTravelTest.java` | SteorraBE |
| `tests/bedrock/EquipmentEnchantmentsTest.java` | SteorraBE |
| `tests/bedrock/GameplayTimingTest.java` | SteorraBE |
| `tests/bedrock/ItemDropTest.java` | SteorraBE |
| `tests/bedrock/packet/BiomeDefinitionListTest.java` | SteorraBE |
| `tests/bedrock/packet/CommandPacketTest.java` | SteorraBE |
| `tests/bedrock/packet/SkinPolicyTest.java` | Network |
| `tests/bedrock/PlayerCommandTest.java` | SteorraBE |
| `tests/bedrock/RecipeBatchTest.java` | SteorraBE |
| `tests/bedrock/registry/CompiledPaletteTest.java` | SteorraBE |
| `tests/bedrock/ServerSessionTest.java` | SteorraBE |
| `tests/bedrock/SessionCompatibilityTest.java` | SteorraBE |
| `tests/bedrock/TransportAuthenticationTest.java` | Network, fixture shared with SteorraBE |
| `tests/nethernet/NetherNetDiscoveryTest.java` | Optional NetherNet provider |
| `tests/nethernet/NetherNetLifecycleTest.java` | Optional NetherNet provider |
| `tests/nethernet/NetherNetPacingTest.java` | Optional NetherNet provider |
| `tests/raknet/RakNetPacingTest.java` | Network |
| `tests/RakNetAdmissionTest.java` | Network |
| `tests/RakNetBufferTest.java` | Network |
| `tests/RakNetLoopbackTest.java` | Network |
