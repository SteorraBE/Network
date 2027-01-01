package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.api.nbt.NbtFormat;
import com.jaiden.steorra.api.nbt.NbtIo;
import com.jaiden.steorra.core.network.bedrock.BedrockBinary;
import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class BedrockPacketCodec {
    private static final byte[] DEFAULT_PLAYER_SKIN = createDefaultPlayerSkin();
    private static final int UNKNOWN_BUILD_PLATFORM = -1;
    private static final int MAX_LOGIN_REQUEST_SIZE = 2 * 1024 * 1024;
    private static final int MAX_AUTH_JSON_SIZE = 512 * 1024;
    private static final int MAX_CLIENT_JWT_SIZE = 2 * 1024 * 1024;
    private static final int MAX_RESOURCE_PACK_IDS = 4096;
    private static final int MAX_RESOURCE_PACK_ID_BYTES = 4096;
    private static final int MAX_PLAYER_AUTH_INPUT_FLAGS = 128;
    private static final int MAX_PLAYER_BLOCK_ACTIONS = 100;
    private static final int MAX_SWING_SOURCE_BYTES = 32;
    private static final int MAX_TEXT_BYTES = 1024;

    private BedrockPacketCodec() {}

    /** Reads one payload without taking ownership. Returns null for an unknown ID. */
    public static BedrockPacket decode(int packetId, ByteBuf payload) {
        return switch (packetId) {
            case BedrockProtocol.ANVIL_DAMAGE_PACKET -> {
                var position = BedrockBinary.readBlockPosition(payload);
                requireFullyRead(payload, "AnvilDamage");
                yield new BedrockInventory.AnvilDamage(position);
            }
            case BedrockProtocol.REQUEST_NETWORK_SETTINGS_PACKET -> decodeRequestNetworkSettings(payload);
            case BedrockProtocol.LOGIN_PACKET -> decodeLogin(payload);
            case BedrockProtocol.CLIENT_CACHE_STATUS_PACKET -> {
                if (payload.readableBytes() != 1) {
                    throw new IllegalArgumentException("Expected a single ClientCacheStatus boolean");
                }
                yield new ClientCacheStatusPacket(readFlag(payload));
            }
            case BedrockProtocol.RESOURCE_PACK_CLIENT_RESPONSE_PACKET -> decodeResourcePackClientResponse(payload);
            case BedrockProtocol.RESOURCE_PACK_CHUNK_REQUEST_PACKET -> decodeResourcePackChunkRequest(payload);
            case BedrockProtocol.TEXT_PACKET -> decodeText(payload);
            case BedrockCommands.COMMAND_REQUEST -> BedrockCommands.decodeRequest(payload);
            case BedrockForms.SETTINGS_REQUEST -> {
                if (payload.isReadable()) throw new IllegalArgumentException("Unexpected ServerSettingsRequest payload");
                yield new BedrockForms.SettingsRequest();
            }
            case BedrockForms.RESPONSE_PACKET -> BedrockForms.decode(payload);
            case BedrockProtocol.SERVERBOUND_CURSOR_ITEM_DRAG_PACKET -> {
                if (payload.readableBytes() != 1 || payload.getUnsignedByte(payload.readerIndex()) > 1)
                    throw new IllegalArgumentException("Invalid cursor drag state");
                yield new BedrockInventory.CursorDrag(payload.readUnsignedByte() == 0);
            }
            case BedrockProtocol.INVENTORY_TRANSACTION_PACKET -> BedrockInventoryCodec.transaction(payload);
            case BedrockProtocol.MOB_EQUIPMENT_PACKET -> BedrockInventoryCodec.equipment(payload);
            case BedrockProtocol.CONTAINER_CLOSE_PACKET -> BedrockInventoryCodec.closeContainer(payload);
            case BedrockProtocol.PLAYER_HOTBAR_PACKET -> BedrockInventoryCodec.selection(payload);
            case BedrockProtocol.MOVE_PLAYER_PACKET -> decodeMovePlayer(payload);
            case BedrockProtocol.UPDATE_BLOCK_PACKET -> decodeUpdateBlock(payload);
            case BedrockProtocol.LEVEL_EVENT_PACKET -> decodeLevelEvent(payload);
            case BedrockProtocol.PLAYER_SKIN_PACKET -> PlayerSkinPacket.read(payload);
            case BedrockProtocol.LEVEL_SOUND_EVENT_PACKET -> LevelSoundEventPacket.read(payload);
            case BedrockProtocol.ITEM_STACK_REQUEST_PACKET -> StackPackets.read(payload);
            case BedrockProtocol.INTERACT_PACKET -> decodeInteract(payload);
            case BedrockProtocol.BLOCK_PICK_REQUEST_PACKET -> {
                var pos = BedrockBinary.readBlockPosition(payload);
                var pick = new BlockPickRequestPacket(new com.jaiden.steorra.api.world.BlockPosition(pos.x(), pos.y(), pos.z()),
                        readFlag(payload), payload.readUnsignedByte());
                requireFullyRead(payload, "BlockPickRequest");
                yield pick;
            }
            case BedrockProtocol.PLAYER_TOGGLE_ARMOR_VISIBILITY_REQUEST_PACKET -> {
                var visibility = new BedrockInventory.ArmorVisibility(readFlag(payload));
                requireFullyRead(payload, "PlayerToggleArmorVisibilityRequest");
                yield visibility;
            }
            case BedrockProtocol.SET_PLAYER_FURNACE_OPTIONS_PACKET -> {
                var options = new BedrockInventory.FurnaceOptions(payload.readUnsignedByte(),
                        BedrockBinary.readVarInt(payload), readFlag(payload), BedrockBinary.readVarInt(payload));
                requireFullyRead(payload, "SetPlayerFurnaceOptions");
                yield options;
            }
            case BedrockProtocol.SET_PLAYER_INVENTORY_OPTIONS_PACKET -> {
                var options = new BedrockInventory.ScreenOptions(BedrockBinary.readVarInt(payload),
                        BedrockBinary.readVarInt(payload), readFlag(payload), BedrockBinary.readVarInt(payload),
                        BedrockBinary.readVarInt(payload));
                requireFullyRead(payload, "SetPlayerInventoryOptions");
                yield options;
            }
            case BedrockProtocol.REQUEST_ABILITY_PACKET -> {
                int ability = BedrockBinary.readVarInt(payload);
                int type = payload.readUnsignedByte();
                boolean enabled = readFlag(payload);
                float value = payload.readFloatLE();
                if (type > 2 || !Float.isFinite(value)) throw new IllegalArgumentException("Invalid ability value");
                requireFullyRead(payload, "RequestAbility");
                yield new RequestAbilityPacket(ability, type, enabled, value);
            }
            case BedrockProtocol.EMOTE_PACKET -> {
                long actor = BedrockBinary.readUnsignedVarLong(payload);
                String id = BedrockBinary.readString(payload, 36);
                if (id.length() != 36) throw new IllegalArgumentException("Invalid emote UUID");
                var emote = new EmotePacket(actor, UUID.fromString(id), BedrockBinary.readUnsignedVarInt(payload),
                        BedrockBinary.readString(payload, 128), BedrockBinary.readString(payload, 256), payload.readUnsignedByte());
                requireFullyRead(payload, "Emote");
                yield emote;
            }
            case BedrockProtocol.EMOTE_LIST_PACKET -> {
                long actor = BedrockBinary.readUnsignedVarLong(payload);
                int count = BedrockBinary.readUnsignedVarInt(payload);
                if (count < 0 || count > 6) throw new IllegalArgumentException("Invalid emote count");
                var ids = new ArrayList<UUID>(count);
                for (int i = 0; i < count; i++) ids.add(BedrockBinary.readUuid(payload));
                requireFullyRead(payload, "EmoteList");
                yield new EmoteListPacket(actor, ids);
            }
            case BedrockProtocol.ACTOR_EVENT_PACKET -> {
                long actor = BedrockBinary.readUnsignedVarLong(payload);
                int eventId = payload.readUnsignedByte();
                int data = BedrockBinary.readVarInt(payload);
                var position = readFlag(payload) ? LevelSoundEventPacket.Position.read(payload) : null;
                requireFullyRead(payload, "ActorEvent");
                yield new ActorEventPacket(actor, eventId, data, position);
            }
            case BedrockProtocol.PLAYER_ACTION_PACKET -> decodePlayerAction(payload);
            case BedrockProtocol.SET_ACTOR_MOTION_PACKET -> decodeSetActorMotion(payload);
            case BedrockProtocol.SET_ACTOR_LINK_PACKET -> decodeSetActorLink(payload);
            case BedrockProtocol.SET_HEALTH_PACKET -> decodeSetHealth(payload);
            case BedrockProtocol.SET_SPAWN_POSITION_PACKET -> decodeSetSpawnPosition(payload);
            case BedrockProtocol.ANIMATE_PACKET -> decodeAnimate(payload);
            case BedrockProtocol.RESPAWN_PACKET -> decodeRespawn(payload);
            case BedrockProtocol.CHANGE_DIMENSION_PACKET -> decodeChangeDimension(payload);
            case BedrockProtocol.SET_PLAYER_GAME_TYPE_PACKET -> decodeSetPlayerGameType(payload);
            case BedrockProtocol.REQUEST_CHUNK_RADIUS_PACKET -> decodeRequestChunkRadius(payload);
            case BedrockProtocol.SET_LOCAL_PLAYER_AS_INITIALIZED_PACKET -> decodeSetLocalPlayerAsInitialized(payload);
            case BedrockProtocol.NETWORK_STACK_LATENCY_PACKET -> decodeNetworkStackLatency(payload);
            case BedrockProtocol.CLIENT_MOVEMENT_PREDICTION_SYNC_PACKET -> ClientMovementPredictionSyncPacket.decode(payload);
            case BedrockProtocol.PLAYER_AUTH_INPUT_PACKET -> decodePlayerAuthInput(payload);
            case BedrockProtocol.PACKET_VIOLATION_WARNING_PACKET -> decodePacketViolationWarning(payload);
            case BedrockProtocol.SERVERBOUND_LOADING_SCREEN_PACKET -> decodeServerboundLoadingScreen(payload);
            default -> ClientRequests.decode(packetId, payload);
        };
    }

    static boolean readFlag(ByteBuf payload) {
        int value = payload.readUnsignedByte();
        if (value > 1) throw new IllegalArgumentException("Invalid boolean");
        return value == 1;
    }

    /** Encode a payload without its header. The caller must release the returned buffer. */
    public static ByteBuf encode(BedrockPacket packet) {
        if (packet instanceof PlayerSkinPacket change) {
            ByteBuf out = Unpooled.buffer();
            BedrockBinary.writeUuid(out, change.uuid());
            writePlayerSkin(out, change.uuid(), change.skin());
            return out.writeZero(2);
        }
        if (packet instanceof LevelSoundEventPacket sound) return sound.write();
        if (packet instanceof StackPackets.Requests requests) {
            ByteBuf output = Unpooled.buffer();
            try {
                BedrockBinary.writeUnsignedVarInt(output, requests.entries().size());
                for (var request : requests.entries()) request.write(output);
                return output;
            } catch (RuntimeException error) {
                output.release();
                throw error;
            }
        }
        if (packet instanceof StackPackets.Responses responses) return responses.write();
        if (packet instanceof EmotePacket emote) {
            ByteBuf out = Unpooled.buffer();
            BedrockBinary.writeUnsignedVarLong(out, emote.runtimeId());
            BedrockBinary.writeString(out, emote.emoteId().toString());
            BedrockBinary.writeUnsignedVarInt(out, emote.durationTicks());
            BedrockBinary.writeString(out, emote.xuid());
            BedrockBinary.writeString(out, emote.platformId());
            return out.writeByte(emote.flags());
        }
        if (packet instanceof EmoteListPacket list) {
            ByteBuf out = Unpooled.buffer();
            BedrockBinary.writeUnsignedVarLong(out, list.runtimeId());
            BedrockBinary.writeUnsignedVarInt(out, list.emotes().size());
            for (var id : list.emotes()) BedrockBinary.writeUuid(out, id);
            return out;
        }
        if (packet instanceof ResourcePackDataInfoPacket info) {
            ByteBuf out = Unpooled.buffer();
            BedrockBinary.writeString(out, info.packId());
            out.writeIntLE(info.chunkSize()).writeIntLE(info.chunkCount()).writeLongLE(info.size());
            BedrockBinary.writeString(out, info.sha256());
            out.writeBoolean(false).writeByte(0);
            return out;
        }
        if (packet instanceof ResourcePackChunkDataPacket chunk) {
            ByteBuf out = Unpooled.buffer();
            BedrockBinary.writeString(out, chunk.packId());
            out.writeIntLE(chunk.chunk()).writeLongLE(chunk.offset());
            BedrockBinary.writeUnsignedVarInt(out, chunk.bytes().length);
            out.writeBytes(chunk.bytes());
            return out;
        }
        if (packet instanceof BedrockScoreboard.Display display) return BedrockScoreboard.encode(display);
        if (packet instanceof BedrockScoreboard.Scores scores) return BedrockScoreboard.encode(scores);
        if (packet instanceof BedrockScoreboard.Remove remove) return BedrockScoreboard.encode(remove);
        if (packet instanceof ClientRequests reply) return ClientRequests.encode(reply);
        if (packet instanceof TextPacket message) return encodeText(message);
        if (packet instanceof BedrockCommands.Available commands) return BedrockCommands.encodeAvailable(commands);
        if (packet instanceof BedrockForms.Request form) return BedrockForms.encode(form.id(), form.json());
        if (packet instanceof BedrockForms.SettingsResponse settings) return BedrockForms.encode(0, settings.json());
        if (packet instanceof AddActorPacket actor) return encodeAddActor(actor);
        if (packet instanceof PassiveActorDataPacket cow) {
            ByteBuf output = Unpooled.buffer();
            BedrockBinary.writeUnsignedVarLong(output, cow.runtimeId());
            writeMobMetadata(output, cow.width(), cow.height(), cow.baby(), cow.inLove(), 0);
            output.writeZero(3);
            return output;
        }
        if (packet instanceof MoveActorAbsolutePacket motion) return encodeMoveActorAbsolute(motion);
        if (packet instanceof BedrockInventory.EnchantOptions options) return BedrockInventoryCodec.enchantOptions(options);
        if (packet instanceof BedrockInventory.ItemRegistry registry) return BedrockInventoryCodec.registry(registry);
        if (packet instanceof BedrockInventory.CreativeContent content) return BedrockInventoryCodec.creativeContent(content);
        if (packet instanceof BedrockInventory.CraftingData data) return BedrockInventoryCodec.craftingData(data);
        if (packet instanceof BedrockInventory.ArmorEquipment armor) return BedrockInventoryCodec.armor(armor);
        if (packet instanceof BedrockInventory.FurnaceProperty property) return BedrockInventoryCodec.furnaceProperty(property);
        if (packet instanceof BedrockInventory.UiItem item) return BedrockInventoryCodec.uiItem(item);
        if (packet instanceof BedrockInventory.FurnaceOptions options) {
            ByteBuf output = Unpooled.buffer(4);
            output.writeByte(options.type());
            BedrockBinary.writeVarInt(output, options.tab());
            output.writeBoolean(options.filtering());
            BedrockBinary.writeVarInt(output, options.layout());
            return output;
        }
        if (packet instanceof BedrockInventory.ItemCooldown cooldown) {
            ByteBuf output = Unpooled.buffer();
            BedrockBinary.writeString(output, cooldown.category());
            BedrockBinary.writeVarInt(output, cooldown.ticks());
            return output;
        }
        if (packet instanceof BedrockInventory.ScreenOptions options) return BedrockInventoryCodec.screenOptions(options);
        if (packet instanceof BedrockInventory.Abilities abilities) return BedrockInventoryCodec.abilities(abilities);
        if (packet instanceof UpdatePlayerGameTypePacket mode) {
            ByteBuf output = Unpooled.buffer();
            BedrockBinary.writeVarInt(output, mode.gameMode());
            BedrockBinary.writeVarLong(output, mode.entityUniqueId());
            BedrockBinary.writeUnsignedVarLong(output, mode.tick());
            return output;
        }
        if (packet instanceof BedrockInventory.CursorItem cursor) return BedrockInventoryCodec.cursor(cursor);
        if (packet instanceof BedrockInventory.HotbarItem item) return BedrockInventoryCodec.hotbar(item);
        if (packet instanceof BedrockInventory.OpenPlayerInventory open) return BedrockInventoryCodec.openInventory(open);
        if (packet instanceof BedrockInventory.ChestData chest) return BedrockInventoryCodec.blockEntity(chest.position(), chest.ender() ? "EnderChest" : "Chest", chest.partner(), chest.lead());
        if (packet instanceof BedrockInventory.SignData sign) return BedrockInventoryCodec.sign(sign);
        if (packet instanceof BedrockInventory.HopperData hopper) return BedrockInventoryCodec.blockEntity(hopper.position(), "Hopper");
        if (packet instanceof BedrockInventory.FurnaceData furnace) return BedrockInventoryCodec.blockEntity(furnace.position(), "Furnace");
        if (packet instanceof BedrockInventory.AddItem item) return BedrockInventoryCodec.addItem(item);
        if (packet instanceof BedrockInventory.TakeItem item) return BedrockInventoryCodec.takeItem(item);
        if (packet instanceof BedrockInventory.FinishedEating eating) {
            return Unpooled.buffer(6).writeShortLE(eating.itemId()).writeIntLE(1);
        }
        if (packet instanceof BedrockInventory.CloseContainer close) return BedrockInventoryCodec.closeContainer(close);
        if (packet instanceof BedrockInventory.Content content) return BedrockInventoryCodec.content(content);
        if (packet instanceof BedrockInventory.Equipment equipment) return BedrockInventoryCodec.equipment(equipment);
        if (packet instanceof BedrockInventory.Selection selection) return BedrockInventoryCodec.selection(selection);
        if (packet instanceof AddPlayerPacket player) {
            return encodeAddPlayer(player);
        }
        if (packet instanceof RemoveActorPacket actor) {
            ByteBuf output = Unpooled.buffer(11);
            BedrockBinary.writeVarLong(output, actor.uniqueId());
            return output;
        }
        if (packet instanceof PlayerListPacket playerList) {
            return encodePlayerList(playerList);
        }
        if (packet instanceof NetworkSettingsPacket settings) {
            ByteBuf output = Unpooled.buffer(10);
            output.writeShortLE(settings.compressionThreshold());
            output.writeShortLE(settings.compressionAlgorithm());
            output.writeBoolean(settings.clientThrottleEnabled());
            output.writeByte(settings.clientThrottleThreshold());
            output.writeFloatLE(settings.clientThrottleScalar());
            output.writeByte(0);
            return output;
        }
        if (packet instanceof PlayStatusPacket status) {
            ByteBuf output = Unpooled.buffer(Integer.BYTES);
            output.writeInt(status.status());
            return output;
        }
        if (packet instanceof ServerToClientHandshakePacket handshake) {
            ByteBuf output = Unpooled.buffer(handshake.jwt().length() + 5);
            BedrockBinary.writeString(output, handshake.jwt());
            return output;
        }
        if (packet instanceof ResourcePacksInfoPacket info) {
            return encodeResourcePacksInfo(info);
        }
        if (packet instanceof ResourcePackStackPacket stack) {
            return encodeResourcePackStack(stack);
        }
        if (packet instanceof AvailableActorIdentifiersPacket identifiers) {
            ByteBuf output = Unpooled.buffer(identifiers.identifiersNbt().length);
            output.writeBytes(identifiers.identifiersNbt());
            return output;
        }
        if (packet instanceof BiomeDefinitionListPacket) {
            return BiomeDefinitionListPacket.encode();
        }
        if (packet instanceof NetworkChunkPublisherUpdatePacket publisherUpdate) {
            return encodeNetworkChunkPublisherUpdate(publisherUpdate);
        }
        if (packet instanceof JigsawStructureDataPacket jigsaw) {
            return Unpooled.wrappedBuffer(NbtIo.writeUnnamed(jigsaw.structureData(), NbtFormat.NETWORK));
        }
        if (packet instanceof VoxelShapesPacket) {
            ByteBuf output = Unpooled.buffer(4);
            BedrockBinary.writeUnsignedVarInt(output, 0);
            BedrockBinary.writeUnsignedVarInt(output, 0);
            output.writeShortLE(0);
            return output;
        }
        if (packet instanceof StartGamePacket startGame) {
            return encodeStartGame(startGame);
        }
        if (packet instanceof PlayerActorDataPacket playerData) {
            return encodePlayerActorData(playerData);
        }
        if (packet instanceof PlayerNameTagPacket tag) {
            ByteBuf output = Unpooled.buffer();
            BedrockBinary.writeUnsignedVarLong(output, tag.runtimeId());
            BedrockBinary.writeUnsignedVarInt(output, 1);
            writeActorDataHeader(output, 4, 4);
            BedrockBinary.writeString(output, tag.text());
            output.writeZero(2);
            BedrockBinary.writeUnsignedVarLong(output, tag.tick());
            return output;
        }
        if (packet instanceof MobEffectPacket effect) {
            ByteBuf output = Unpooled.buffer();
            BedrockBinary.writeUnsignedVarLong(output, effect.runtimeId());
            output.writeByte(effect.operation());
            BedrockBinary.writeVarInt(output, effect.effect());
            BedrockBinary.writeVarInt(output, effect.amplifier());
            output.writeBoolean(true);
            BedrockBinary.writeVarInt(output, effect.ticks());
            BedrockBinary.writeUnsignedVarLong(output, effect.tick());
            return output.writeBoolean(false);
        }
        if (packet instanceof PlayerAttributesPacket attributes) {
            return encodePlayerAttributes(attributes);
        }
        if (packet instanceof PlayerExperiencePacket experience) {
            ByteBuf output = Unpooled.buffer(96);
            BedrockBinary.writeUnsignedVarLong(output, experience.runtimeEntityId());
            BedrockBinary.writeUnsignedVarInt(output, 2);
            writeAttribute(output, "minecraft:player.level", experience.maxLevel(),
                    experience.level(), 0);
            writeAttribute(output, "minecraft:player.experience", 1, experience.progress(), 0);
            BedrockBinary.writeUnsignedVarLong(output, experience.tick());
            return output;
        }
        if (packet instanceof ActorHealthPacket health) {
            ByteBuf output = Unpooled.buffer();
            BedrockBinary.writeUnsignedVarLong(output, health.runtimeId());
            BedrockBinary.writeUnsignedVarInt(output, 1);
            writeAttribute(output, "minecraft:health", health.maxHealth(), health.health(), health.maxHealth());
            BedrockBinary.writeUnsignedVarLong(output, 0);
            return output;
        }
        if (packet instanceof ActorEventPacket event) {
            ByteBuf output = Unpooled.buffer();
            BedrockBinary.writeUnsignedVarLong(output, event.runtimeId());
            output.writeByte(event.eventId());
            BedrockBinary.writeVarInt(output, event.data());
            output.writeBoolean(event.fireAt() != null);
            if (event.fireAt() != null) event.fireAt().write(output);
            return output;
        }
        if (packet instanceof DisconnectPacket disconnect) {
            ByteBuf output = Unpooled.buffer();
            BedrockBinary.writeVarInt(output, 0);
            BedrockBinary.writeUnsignedVarInt(output, 0);
            BedrockBinary.writeString(output, disconnect.message());
            BedrockBinary.writeString(output, "");
            return output;
        }
        if (packet instanceof DeathInfoPacket death) {
            ByteBuf output = Unpooled.buffer();
            BedrockBinary.writeString(output, death.message());
            return output.writeByte(0);
        }
        if (packet instanceof CorrectPlayerMovePredictionPacket correction) {
            ByteBuf output = Unpooled.buffer(45);
            output.writeByte(0);
            output.writeFloatLE(correction.x());
            output.writeFloatLE(correction.y());
            output.writeFloatLE(correction.z());
            output.writeFloatLE(0);
            output.writeFloatLE(0);
            output.writeFloatLE(0);
            output.writeFloatLE(correction.pitch());
            output.writeFloatLE(correction.yaw());
            output.writeBoolean(false);
            output.writeBoolean(correction.onGround());
            BedrockBinary.writeUnsignedVarLong(output, correction.tick());
            return output;
        }
        if (packet instanceof InteractPacket interact) {
            return encodeInteract(interact);
        }
        if (packet instanceof ClientMovementPredictionSyncPacket prediction) return prediction.encode();
        if (packet instanceof PlayerAuthInputPacket playerAuthInput) {
            return encodePlayerAuthInput(playerAuthInput);
        }
        if (packet instanceof ServerboundLoadingScreenPacket loadingScreen) {
            return encodeServerboundLoadingScreen(loadingScreen);
        }
        if (packet instanceof MovePlayerPacket movePlayer) {
            return encodeMovePlayer(movePlayer);
        }
        if (packet instanceof UpdateBlockPacket updateBlock) {
            return encodeUpdateBlock(updateBlock);
        }
        if (packet instanceof LevelEventPacket levelEvent) {
            return encodeLevelEvent(levelEvent);
        }
        if (packet instanceof PlayerActionPacket playerAction) {
            return encodePlayerAction(playerAction);
        }
        if (packet instanceof AnimatePacket animation) {
            return encodeAnimate(animation);
        }
        if (packet instanceof SetActorMotionPacket actorMotion) {
            ByteBuf output = Unpooled.buffer(32);
            BedrockBinary.writeUnsignedVarLong(output, actorMotion.targetRuntimeId());
            output.writeFloatLE(actorMotion.motionX());
            output.writeFloatLE(actorMotion.motionY());
            output.writeFloatLE(actorMotion.motionZ());
            BedrockBinary.writeUnsignedVarLong(output, actorMotion.tick());
            return output;
        }
        if (packet instanceof SetActorLinkPacket actorLink) {
            ByteBuf output = Unpooled.buffer(32);
            BedrockBinary.writeVarLong(output, actorLink.targetAUniqueId());
            BedrockBinary.writeVarLong(output, actorLink.targetBUniqueId());
            output.writeByte(actorLink.type());
            output.writeBoolean(actorLink.immediate());
            output.writeBoolean(actorLink.passengerInitiated());
            output.writeFloatLE(actorLink.vehicleAngularVelocity());
            return output;
        }
        if (packet instanceof SetHealthPacket health) {
            ByteBuf output = Unpooled.buffer(5);
            BedrockBinary.writeVarInt(output, health.health());
            return output;
        }
        if (packet instanceof SetSpawnPositionPacket spawnPosition) {
            return encodeSetSpawnPosition(spawnPosition);
        }
        if (packet instanceof RespawnPacket respawn) {
            ByteBuf output = Unpooled.buffer(32);
            output.writeFloatLE(respawn.positionX());
            output.writeFloatLE(respawn.positionY());
            output.writeFloatLE(respawn.positionZ());
            output.writeByte(respawn.state());
            BedrockBinary.writeUnsignedVarLong(output, respawn.playerRuntimeId());
            return output;
        }
        if (packet instanceof ChangeDimensionPacket change) {
            ByteBuf output = Unpooled.buffer(19);
            BedrockBinary.writeVarInt(output, change.dimensionId());
            output.writeFloatLE(change.x()).writeFloatLE(change.y()).writeFloatLE(change.z());
            output.writeBoolean(change.respawn());
            output.writeBoolean(change.loadingScreenId() != null);
            if (change.loadingScreenId() != null) output.writeIntLE(change.loadingScreenId());
            return output;
        }
        if (packet instanceof SetPlayerGameTypePacket gameType) {
            ByteBuf output = Unpooled.buffer(5);
            BedrockBinary.writeVarInt(output, gameType.gameType());
            return output;
        }
        if (packet instanceof NetworkStackLatencyPacket latency) {
            ByteBuf output = Unpooled.buffer(Long.BYTES + 1);
            output.writeLongLE(latency.timestamp());
            output.writeBoolean(latency.fromServer());
            return output;
        }
        if (packet instanceof SetTimePacket setTime) {
            ByteBuf output = Unpooled.buffer(5);
            BedrockBinary.writeVarInt(output, setTime.time());
            return output;
        }
        if (packet instanceof SetCommandsEnabledPacket commandsEnabled) {
            ByteBuf output = Unpooled.buffer(1);
            output.writeBoolean(commandsEnabled.enabled());
            return output;
        }
        if (packet instanceof SetDifficultyPacket difficulty) {
            ByteBuf output = Unpooled.buffer(5);
            BedrockBinary.writeUnsignedVarInt(output, difficulty.difficulty());
            return output;
        }
        if (packet instanceof ChunkRadiusUpdatedPacket radiusUpdated) {
            ByteBuf output = Unpooled.buffer(5);
            BedrockBinary.writeVarInt(output, radiusUpdated.radius());
            return output;
        }
        if (packet instanceof LevelChunkPacket levelChunk) {
            return encodeLevelChunk(levelChunk);
        }
        throw new IllegalArgumentException("Packet 0x" + Integer.toHexString(packet.packetId()) +
                " is not server-encodable yet");
    }

    private static RequestNetworkSettingsPacket decodeRequestNetworkSettings(ByteBuf payload) {
        if (payload.readableBytes() != Integer.BYTES) {
            throw new IllegalArgumentException("RequestNetworkSettings must contain only the protocol version");
        }
        return new RequestNetworkSettingsPacket(payload.readInt());
    }

    private static LoginPacket decodeLogin(ByteBuf payload) {
        if (payload.readableBytes() < Integer.BYTES) {
            throw new IllegalArgumentException("Truncated Login packet");
        }
        int protocolVersion = payload.readInt();
        byte[] connectionRequestBytes = BedrockBinary.readByteArray(payload, MAX_LOGIN_REQUEST_SIZE);
        if (payload.isReadable()) {
            throw new IllegalArgumentException("Trailing bytes in Login packet");
        }

        ByteBuf connectionRequest = Unpooled.wrappedBuffer(connectionRequestBytes);
        String authInfoJson = readLittleEndianLengthString(connectionRequest, MAX_AUTH_JSON_SIZE, "authentication JSON");
        String clientDataJwt = readLittleEndianLengthString(connectionRequest, MAX_CLIENT_JWT_SIZE, "client-data JWT");
        if (connectionRequest.isReadable()) {
            throw new IllegalArgumentException("Trailing bytes in Bedrock Login connection request");
        }
        return new LoginPacket(protocolVersion, authInfoJson, clientDataJwt);
    }

    private static ResourcePackClientResponsePacket decodeResourcePackClientResponse(ByteBuf payload) {
        int wireStatus = BedrockBinary.readUnsignedVarInt(payload);
        ResourcePackClientResponsePacket.Status status =
                ResourcePackClientResponsePacket.Status.fromWireValue(wireStatus);
        String responseType = BedrockBinary.readString(payload, 128);

        List<String> packIds = List.of();
        if (status == ResourcePackClientResponsePacket.Status.SEND_PACKS) {
            int count = BedrockBinary.readUnsignedVarInt(payload);
            if (count < 0 || count > MAX_RESOURCE_PACK_IDS) {
                throw new IllegalArgumentException("Invalid requested resource-pack count " + count);
            }
            List<String> mutablePackIds = new ArrayList<>(count);
            for (int index = 0; index < count; index++) {
                mutablePackIds.add(BedrockBinary.readString(payload, MAX_RESOURCE_PACK_ID_BYTES));
            }
            packIds = mutablePackIds;
        }

        if (payload.isReadable()) {
            throw new IllegalArgumentException("Trailing bytes in ResourcePackClientResponse");
        }
        return new ResourcePackClientResponsePacket(status, responseType, packIds);
    }

    private static ResourcePackChunkRequestPacket decodeResourcePackChunkRequest(ByteBuf payload) {
        String id = BedrockBinary.readString(payload, 128);
        int chunk = payload.readIntLE();
        requireFullyRead(payload, "ResourcePackChunkRequest");
        return new ResourcePackChunkRequestPacket(id, chunk);
    }

    private static ByteBuf encodeResourcePacksInfo(ResourcePacksInfoPacket info) {
        ByteBuf output = Unpooled.buffer(32);
        output.writeBoolean(info.forcedToAccept());
        output.writeBoolean(info.hasAddonPacks());
        output.writeBoolean(info.scriptingEnabled());
        output.writeBoolean(info.vibrantVisualsForceDisabled());
        BedrockBinary.writeUuid(output, info.worldTemplateId());
        BedrockBinary.writeString(output, info.worldTemplateVersion());
        BedrockBinary.writeUnsignedVarInt(output, info.packs().size());
        for (var entry : info.packs()) {
            BedrockBinary.writeUuid(output, UUID.fromString(entry.packId()));
            BedrockBinary.writeString(output, entry.version());
            output.writeLongLE(entry.size());
            BedrockBinary.writeString(output, "");
            BedrockBinary.writeString(output, "");
            BedrockBinary.writeString(output, "");
            output.writeBoolean(false).writeBoolean(false).writeBoolean(false);
            BedrockBinary.writeString(output, "");
        }
        return output;
    }

    private static ByteBuf encodeResourcePackStack(ResourcePackStackPacket stack) {
        ByteBuf output = Unpooled.buffer(64);
        output.writeBoolean(stack.forcedToAccept());
        BedrockBinary.writeUnsignedVarInt(output, stack.packs().size());
        for (ResourcePackStackPacket.Entry entry : stack.packs()) {
            BedrockBinary.writeString(output, entry.packId());
            BedrockBinary.writeString(output, entry.version());
            BedrockBinary.writeString(output, entry.subPackName());
        }
        BedrockBinary.writeString(output, stack.baseGameVersion());

        output.writeIntLE(0);
        output.writeBoolean(stack.experimentsEverToggled());
        output.writeByte(stack.includeEditorPacks() ? 1 : 0);
        return output;
    }

    private static InteractPacket decodeInteract(ByteBuf payload) {
        if (payload.readableBytes() < 2) {
            throw new IllegalArgumentException("Truncated Interact packet");
        }

        int action = payload.readUnsignedByte();
        long targetRuntimeId = BedrockBinary.readUnsignedVarLong(payload);
        if (!payload.isReadable()) {
            throw new IllegalArgumentException("Truncated Interact position-presence flag");
        }

        boolean hasPosition = readFlag(payload);
        InteractPacket.Position position = null;
        if (hasPosition) {
            if (payload.readableBytes() < 3 * Float.BYTES) {
                throw new IllegalArgumentException("Truncated Interact position for action " + action);
            }
            position = new InteractPacket.Position(
                    payload.readFloatLE(), payload.readFloatLE(), payload.readFloatLE());
        }

        requireFullyRead(payload, "Interact");
        return new InteractPacket(action, targetRuntimeId, position);
    }

    private static ByteBuf encodeInteract(InteractPacket packet) {
        ByteBuf output = Unpooled.buffer(24);
        output.writeByte(packet.action());
        BedrockBinary.writeUnsignedVarLong(output, packet.targetRuntimeId());

        InteractPacket.Position position = packet.position();
        output.writeBoolean(position != null);
        if (position != null) {
            output.writeFloatLE(position.x());
            output.writeFloatLE(position.y());
            output.writeFloatLE(position.z());
        }
        return output;
    }

    private static ServerboundLoadingScreenPacket decodeServerboundLoadingScreen(ByteBuf payload) {
        int type = BedrockBinary.readVarInt(payload);
        boolean hasLoadingScreenId = readFlag(payload);
        Integer loadingScreenId = hasLoadingScreenId ? payload.readIntLE() : null;
        requireFullyRead(payload, "ServerboundLoadingScreen");
        return new ServerboundLoadingScreenPacket(type, loadingScreenId);
    }

    private static ByteBuf encodeServerboundLoadingScreen(ServerboundLoadingScreenPacket packet) {
        ByteBuf output = Unpooled.buffer(8);
        BedrockBinary.writeVarInt(output, packet.type());
        Integer loadingScreenId = packet.loadingScreenId();
        output.writeBoolean(loadingScreenId != null);
        if (loadingScreenId != null) {
            output.writeIntLE(loadingScreenId);
        }
        return output;
    }

    private static PlayerAuthInputPacket decodePlayerAuthInput(ByteBuf payload) {
        float pitch = payload.readFloatLE();
        float yaw = payload.readFloatLE();
        float positionX = payload.readFloatLE();
        float positionY = payload.readFloatLE();
        float positionZ = payload.readFloatLE();
        float motionX = payload.readFloatLE();
        float motionY = payload.readFloatLE();
        float headYaw = payload.readFloatLE();

        int flagCount = BedrockBinary.readUnsignedVarInt(payload);
        if (flagCount < 0 || flagCount > MAX_PLAYER_AUTH_INPUT_FLAGS) {
            throw new IllegalArgumentException("Invalid PlayerAuthInput flag count " + flagCount);
        }
        List<Integer> inputFlags = new ArrayList<>(flagCount);
        for (int index = 0; index < flagCount; index++) {
            inputFlags.add(BedrockBinary.readVarInt(payload));
        }

        int inputMode = BedrockBinary.readUnsignedVarInt(payload);
        int playMode = BedrockBinary.readUnsignedVarInt(payload);
        int interactionModel = BedrockBinary.readVarInt(payload);
        float interactRotationX = payload.readFloatLE();
        float interactRotationY = payload.readFloatLE();
        long inputTick = BedrockBinary.readUnsignedVarLong(payload);
        float deltaX = payload.readFloatLE();
        float deltaY = payload.readFloatLE();
        float deltaZ = payload.readFloatLE();

        BedrockInventory.ItemUse itemUse = readFlag(payload) ? BedrockInventoryCodec.packedUse(payload) : null;
        boolean hasStackRequest = readFlag(payload);
        if (inputFlags.contains(PlayerAuthInputPacket.FLAG_PERFORM_ITEM_STACK_REQUEST) != hasStackRequest)
            throw new IllegalArgumentException("Mismatched stack request flag");
        var stackRequest = hasStackRequest ? StackPackets.readOne(payload) : null;

        List<PlayerAuthInputPacket.BlockAction> blockActions = List.of();
        if (readFlag(payload)) {
            int actionCount = BedrockBinary.readUnsignedVarInt(payload);
            if (actionCount < 0 || actionCount > MAX_PLAYER_BLOCK_ACTIONS) {
                throw new IllegalArgumentException("Invalid PlayerAuthInput block-action count " + actionCount);
            }
            List<PlayerAuthInputPacket.BlockAction> mutableActions = new ArrayList<>(actionCount);
            for (int index = 0; index < actionCount; index++) {
                int action = BedrockBinary.readVarInt(payload);
                BedrockBinary.BlockPosition blockPosition = BedrockBinary.readBlockPosition(payload);
                int face = BedrockBinary.readVarInt(payload);
                mutableActions.add(new PlayerAuthInputPacket.BlockAction(action, blockPosition, face));
            }
            blockActions = mutableActions;
        }

        PlayerAuthInputPacket.VehicleRotation vehicleRotation = null;
        if (readFlag(payload)) {
            vehicleRotation = new PlayerAuthInputPacket.VehicleRotation(
                    payload.readFloatLE(), payload.readFloatLE());
        }

        Long predictedVehicle = null;
        if (readFlag(payload)) {
            predictedVehicle = BedrockBinary.readVarLong(payload);
        }

        float analogMoveX = payload.readFloatLE();
        float analogMoveY = payload.readFloatLE();
        float cameraOrientationX = payload.readFloatLE();
        float cameraOrientationY = payload.readFloatLE();
        float cameraOrientationZ = payload.readFloatLE();
        float rawMoveX = payload.readFloatLE();
        float rawMoveY = payload.readFloatLE();

        requireFullyRead(payload, "PlayerAuthInput");
        return new PlayerAuthInputPacket(
                pitch, yaw,
                positionX, positionY, positionZ,
                motionX, motionY, headYaw,
                inputFlags,
                inputMode, playMode, interactionModel,
                interactRotationX, interactRotationY,
                inputTick,
                deltaX, deltaY, deltaZ,
                blockActions,
                vehicleRotation,
                predictedVehicle,
                analogMoveX, analogMoveY,
                cameraOrientationX, cameraOrientationY, cameraOrientationZ,
                rawMoveX, rawMoveY,
                itemUse, stackRequest
        );
    }

    private static ByteBuf encodePlayerAuthInput(PlayerAuthInputPacket packet) {
        boolean hasStackRequest = packet.stackRequest() != null;
        if (packet.hasInputFlag(PlayerAuthInputPacket.FLAG_PERFORM_ITEM_STACK_REQUEST) != hasStackRequest)
            throw new IllegalArgumentException("Mismatched stack request flag");

        ByteBuf output = Unpooled.buffer(160);
        output.writeFloatLE(packet.pitch());
        output.writeFloatLE(packet.yaw());
        output.writeFloatLE(packet.positionX());
        output.writeFloatLE(packet.positionY());
        output.writeFloatLE(packet.positionZ());
        output.writeFloatLE(packet.motionX());
        output.writeFloatLE(packet.motionY());
        output.writeFloatLE(packet.headYaw());

        BedrockBinary.writeUnsignedVarInt(output, packet.inputFlags().size());
        for (int flag : packet.inputFlags()) {
            BedrockBinary.writeVarInt(output, flag);
        }

        BedrockBinary.writeUnsignedVarInt(output, packet.inputMode());
        BedrockBinary.writeUnsignedVarInt(output, packet.playMode());
        BedrockBinary.writeVarInt(output, packet.interactionModel());
        output.writeFloatLE(packet.interactRotationX());
        output.writeFloatLE(packet.interactRotationY());
        BedrockBinary.writeUnsignedVarLong(output, packet.inputTick());
        output.writeFloatLE(packet.deltaX());
        output.writeFloatLE(packet.deltaY());
        output.writeFloatLE(packet.deltaZ());

        output.writeBoolean(packet.itemUse() != null);
        if (packet.itemUse() != null) BedrockInventoryCodec.writePackedUse(output, packet.itemUse());
        output.writeBoolean(hasStackRequest);
        if (hasStackRequest) packet.stackRequest().write(output);

        boolean hasBlockActions = packet.hasInputFlag(PlayerAuthInputPacket.FLAG_PERFORM_BLOCK_ACTIONS);
        output.writeBoolean(hasBlockActions);
        if (hasBlockActions) {
            BedrockBinary.writeUnsignedVarInt(output, packet.blockActions().size());
            for (PlayerAuthInputPacket.BlockAction action : packet.blockActions()) {
                BedrockBinary.writeVarInt(output, action.action());
                writeBlockPosition(output, action.blockPosition());
                BedrockBinary.writeVarInt(output, action.face());
            }
        }

        PlayerAuthInputPacket.VehicleRotation vehicleRotation = packet.vehicleRotation();
        boolean hasVehicleData = packet.hasInputFlag(PlayerAuthInputPacket.FLAG_IN_CLIENT_PREDICTED_IN_VEHICLE);
        output.writeBoolean(hasVehicleData);
        if (hasVehicleData) {
            if (vehicleRotation == null) {
                throw new IllegalArgumentException("Predicted-in-vehicle input requires vehicle rotation");
            }
            output.writeFloatLE(vehicleRotation.x());
            output.writeFloatLE(vehicleRotation.y());
        }

        Long predictedVehicle = packet.predictedVehicle();
        output.writeBoolean(hasVehicleData);
        if (hasVehicleData) {
            if (predictedVehicle == null) {
                throw new IllegalArgumentException("Predicted-in-vehicle input requires predicted vehicle id");
            }
            BedrockBinary.writeVarLong(output, predictedVehicle);
        }

        output.writeFloatLE(packet.analogMoveX());
        output.writeFloatLE(packet.analogMoveY());
        output.writeFloatLE(packet.cameraOrientationX());
        output.writeFloatLE(packet.cameraOrientationY());
        output.writeFloatLE(packet.cameraOrientationZ());
        output.writeFloatLE(packet.rawMoveX());
        output.writeFloatLE(packet.rawMoveY());
        return output;
    }

    private static UpdateBlockPacket decodeUpdateBlock(ByteBuf payload) {
        BedrockBinary.BlockPosition blockPosition = BedrockBinary.readBlockPosition(payload);
        int runtimeId = BedrockBinary.readUnsignedVarInt(payload);
        int flags = BedrockBinary.readUnsignedVarInt(payload);
        int layer = BedrockBinary.readUnsignedVarInt(payload);
        requireFullyRead(payload, "UpdateBlock");
        return new UpdateBlockPacket(blockPosition, runtimeId, flags, layer);
    }

    private static ByteBuf encodeUpdateBlock(UpdateBlockPacket packet) {
        ByteBuf output = Unpooled.buffer(24);
        writeBlockPosition(output, packet.blockPosition());
        BedrockBinary.writeUnsignedVarInt(output, packet.blockRuntimeId());
        BedrockBinary.writeUnsignedVarInt(output, packet.flags());
        BedrockBinary.writeUnsignedVarInt(output, packet.layer());
        return output;
    }

    private static LevelEventPacket decodeLevelEvent(ByteBuf payload) {
        int eventId = BedrockBinary.readVarInt(payload);
        float positionX = payload.readFloatLE();
        float positionY = payload.readFloatLE();
        float positionZ = payload.readFloatLE();
        int data = BedrockBinary.readVarInt(payload);
        requireFullyRead(payload, "LevelEvent");
        return new LevelEventPacket(eventId, positionX, positionY, positionZ, data);
    }

    private static ByteBuf encodeLevelEvent(LevelEventPacket packet) {
        ByteBuf output = Unpooled.buffer(24);
        BedrockBinary.writeVarInt(output, packet.eventId());
        output.writeFloatLE(packet.positionX());
        output.writeFloatLE(packet.positionY());
        output.writeFloatLE(packet.positionZ());
        BedrockBinary.writeVarInt(output, packet.data());
        return output;
    }

    private static MovePlayerPacket decodeMovePlayer(ByteBuf payload) {
        long playerRuntimeId = BedrockBinary.readUnsignedVarLong(payload);
        float positionX = payload.readFloatLE();
        float positionY = payload.readFloatLE();
        float positionZ = payload.readFloatLE();
        float pitch = payload.readFloatLE();
        float yaw = payload.readFloatLE();
        float yHeadRotation = payload.readFloatLE();
        MovePlayerPacket.PositionMode positionMode =
                MovePlayerPacket.PositionMode.fromWireValue(payload.readUnsignedByte());
        boolean onGround = readFlag(payload);
        long ridingRuntimeId = BedrockBinary.readUnsignedVarLong(payload);

        boolean hasTeleportData = readFlag(payload);
        MovePlayerPacket.TeleportData teleportData = null;
        if (hasTeleportData) {
            int cause = payload.readIntLE();
            int sourceActorType = payload.readIntLE();
            teleportData = new MovePlayerPacket.TeleportData(cause, sourceActorType);
        }
        long tick = BedrockBinary.readUnsignedVarLong(payload);
        requireFullyRead(payload, "MovePlayer");
        return new MovePlayerPacket(
                playerRuntimeId, positionX, positionY, positionZ, pitch, yaw, yHeadRotation,
                positionMode, onGround, ridingRuntimeId, teleportData, tick
        );
    }

    private static ByteBuf encodeMovePlayer(MovePlayerPacket packet) {
        ByteBuf output = Unpooled.buffer(64);
        BedrockBinary.writeUnsignedVarLong(output, packet.playerRuntimeId());
        output.writeFloatLE(packet.positionX());
        output.writeFloatLE(packet.positionY());
        output.writeFloatLE(packet.positionZ());
        output.writeFloatLE(packet.pitch());
        output.writeFloatLE(packet.yaw());
        output.writeFloatLE(packet.yHeadRotation());
        output.writeByte(packet.positionMode().wireValue());
        output.writeBoolean(packet.onGround());
        BedrockBinary.writeUnsignedVarLong(output, packet.ridingRuntimeId());
        MovePlayerPacket.TeleportData teleportData = packet.teleportData();
        output.writeBoolean(teleportData != null);
        if (teleportData != null) {
            output.writeIntLE(teleportData.cause());
            output.writeIntLE(teleportData.sourceActorType());
        }
        BedrockBinary.writeUnsignedVarLong(output, packet.tick());
        return output;
    }

    private static AnimatePacket decodeAnimate(ByteBuf payload) {
        int action = payload.readUnsignedByte();
        long actorRuntimeId = BedrockBinary.readUnsignedVarLong(payload);
        float data = payload.readFloatLE();
        String swingSource = readFlag(payload) ? BedrockBinary.readString(payload, MAX_SWING_SOURCE_BYTES) : null;
        int hand = payload.readUnsignedByte();
        requireFullyRead(payload, "Animate");
        return new AnimatePacket(action, actorRuntimeId, data, swingSource, hand);
    }

    private static ByteBuf encodeAnimate(AnimatePacket packet) {
        ByteBuf output = Unpooled.buffer(24);
        output.writeByte(packet.action());
        BedrockBinary.writeUnsignedVarLong(output, packet.actorRuntimeId());
        output.writeFloatLE(packet.data());
        output.writeBoolean(packet.swingSource() != null);
        if (packet.swingSource() != null) BedrockBinary.writeString(output, packet.swingSource());
        output.writeByte(packet.hand());
        return output;
    }

    private static PlayerActionPacket decodePlayerAction(ByteBuf payload) {
        long playerRuntimeId = BedrockBinary.readUnsignedVarLong(payload);
        int action = BedrockBinary.readVarInt(payload);
        BedrockBinary.BlockPosition blockPosition = BedrockBinary.readBlockPosition(payload);
        BedrockBinary.BlockPosition resultPosition = BedrockBinary.readBlockPosition(payload);
        int face = BedrockBinary.readVarInt(payload);
        requireFullyRead(payload, "PlayerAction");
        return new PlayerActionPacket(playerRuntimeId, action, blockPosition, resultPosition, face);
    }

    private static ByteBuf encodePlayerAction(PlayerActionPacket packet) {
        ByteBuf output = Unpooled.buffer(48);
        BedrockBinary.writeUnsignedVarLong(output, packet.playerRuntimeId());
        BedrockBinary.writeVarInt(output, packet.action());
        writeBlockPosition(output, packet.blockPosition());
        writeBlockPosition(output, packet.resultPosition());
        BedrockBinary.writeVarInt(output, packet.face());
        return output;
    }

    private static SetActorMotionPacket decodeSetActorMotion(ByteBuf payload) {
        long targetRuntimeId = BedrockBinary.readUnsignedVarLong(payload);
        float motionX = payload.readFloatLE();
        float motionY = payload.readFloatLE();
        float motionZ = payload.readFloatLE();
        long tick = BedrockBinary.readUnsignedVarLong(payload);
        requireFullyRead(payload, "SetActorMotion");
        return new SetActorMotionPacket(targetRuntimeId, motionX, motionY, motionZ, tick);
    }

    private static SetActorLinkPacket decodeSetActorLink(ByteBuf payload) {
        long targetAUniqueId = BedrockBinary.readVarLong(payload);
        long targetBUniqueId = BedrockBinary.readVarLong(payload);
        int type = payload.readUnsignedByte();
        boolean immediate = readFlag(payload);
        boolean passengerInitiated = readFlag(payload);
        float vehicleAngularVelocity = payload.readFloatLE();
        requireFullyRead(payload, "SetActorLink");
        return new SetActorLinkPacket(
                targetAUniqueId, targetBUniqueId, type, immediate, passengerInitiated, vehicleAngularVelocity
        );
    }

    private static SetHealthPacket decodeSetHealth(ByteBuf payload) {
        SetHealthPacket packet = new SetHealthPacket(BedrockBinary.readVarInt(payload));
        requireFullyRead(payload, "SetHealth");
        return packet;
    }

    private static SetSpawnPositionPacket decodeSetSpawnPosition(ByteBuf payload) {
        int spawnPositionType = BedrockBinary.readVarInt(payload);
        BedrockBinary.BlockPosition blockPosition = BedrockBinary.readBlockPosition(payload);
        int dimensionType = BedrockBinary.readVarInt(payload);
        BedrockBinary.BlockPosition spawnBlockPosition = BedrockBinary.readBlockPosition(payload);
        requireFullyRead(payload, "SetSpawnPosition");
        return new SetSpawnPositionPacket(
                spawnPositionType, blockPosition, dimensionType, spawnBlockPosition
        );
    }

    private static ByteBuf encodeSetSpawnPosition(SetSpawnPositionPacket packet) {
        ByteBuf output = Unpooled.buffer(48);
        BedrockBinary.writeVarInt(output, packet.spawnPositionType());
        writeBlockPosition(output, packet.blockPosition());
        BedrockBinary.writeVarInt(output, packet.dimensionType());
        writeBlockPosition(output, packet.spawnBlockPosition());
        return output;
    }

    private static ChangeDimensionPacket decodeChangeDimension(ByteBuf payload) {
        int dimensionId = BedrockBinary.readVarInt(payload);
        float x = payload.readFloatLE();
        float y = payload.readFloatLE();
        float z = payload.readFloatLE();
        boolean respawn = readFlag(payload);
        Integer screenId = readFlag(payload) ? payload.readIntLE() : null;
        requireFullyRead(payload, "ChangeDimension");
        return new ChangeDimensionPacket(dimensionId, x, y, z, respawn, screenId);
    }

    private static RespawnPacket decodeRespawn(ByteBuf payload) {
        float positionX = payload.readFloatLE();
        float positionY = payload.readFloatLE();
        float positionZ = payload.readFloatLE();
        int state = payload.readUnsignedByte();
        long playerRuntimeId = BedrockBinary.readUnsignedVarLong(payload);
        requireFullyRead(payload, "Respawn");
        return new RespawnPacket(positionX, positionY, positionZ, state, playerRuntimeId);
    }

    private static SetPlayerGameTypePacket decodeSetPlayerGameType(ByteBuf payload) {
        SetPlayerGameTypePacket packet = new SetPlayerGameTypePacket(BedrockBinary.readVarInt(payload));
        requireFullyRead(payload, "SetPlayerGameType");
        return packet;
    }

    private static NetworkStackLatencyPacket decodeNetworkStackLatency(ByteBuf payload) {
        if (payload.readableBytes() < Long.BYTES + 1) {
            throw new IllegalArgumentException("Truncated NetworkStackLatency packet");
        }
        long timestamp = payload.readLongLE();
        boolean fromServer = readFlag(payload);
        requireFullyRead(payload, "NetworkStackLatency");
        return new NetworkStackLatencyPacket(timestamp, fromServer);
    }

    private static RequestChunkRadiusPacket decodeRequestChunkRadius(ByteBuf payload) {
        int radius = BedrockBinary.readVarInt(payload);
        if (!payload.isReadable()) {
            throw new IllegalArgumentException("RequestChunkRadius is missing maxRadius");
        }
        int maxRadius = payload.readUnsignedByte();
        if (payload.isReadable()) {
            throw new IllegalArgumentException("Trailing bytes in RequestChunkRadius");
        }
        return new RequestChunkRadiusPacket(radius, maxRadius);
    }

    private static SetLocalPlayerAsInitializedPacket decodeSetLocalPlayerAsInitialized(ByteBuf payload) {
        long runtimeEntityId = BedrockBinary.readUnsignedVarLong(payload);
        if (payload.isReadable()) {
            throw new IllegalArgumentException("Trailing bytes in SetLocalPlayerAsInitialized");
        }
        return new SetLocalPlayerAsInitializedPacket(runtimeEntityId);
    }

    private static ByteBuf encodePlayerActorData(PlayerActorDataPacket packet) {
        ByteBuf output = Unpooled.buffer(40);
        BedrockBinary.writeUnsignedVarLong(output, packet.runtimeEntityId());
        writePlayerMetadata(output, packet);
        BedrockBinary.writeUnsignedVarLong(output, packet.tick());
        return output;
    }

    private static void writePlayerMetadata(ByteBuf output, PlayerActorDataPacket packet) {
        BedrockBinary.writeUnsignedVarInt(output, 6);
        writeActorDataHeader(output, 0, 7);
        BedrockBinary.writeVarLong(output, packet.flags());
        writeActorDataHeader(output, 139, 7);
        BedrockBinary.writeVarLong(output, packet.hideArmor() ? 1L << (132 - 128) : 0L);
        writeActorDataHeader(output, 7, 1);
        output.writeShortLE(packet.air());
        writeActorDataHeader(output, 42, 1);
        output.writeShortLE(PlayerActorDataPacket.MAX_AIR);
        writeActorDataHeader(output, 53, 3);
        output.writeFloatLE(PlayerActorDataPacket.WIDTH);
        writeActorDataHeader(output, 54, 3);
        output.writeFloatLE(packet.height());
        BedrockBinary.writeUnsignedVarInt(output, 0);
        BedrockBinary.writeUnsignedVarInt(output, 0);
    }

    private static ByteBuf encodeAddActor(AddActorPacket packet) {
        ByteBuf output = Unpooled.buffer();
        BedrockBinary.writeVarLong(output, packet.runtimeId());
        BedrockBinary.writeUnsignedVarLong(output, packet.runtimeId());
        BedrockBinary.writeString(output, packet.identifier());
        output.writeFloatLE(packet.x()).writeFloatLE(packet.y()).writeFloatLE(packet.z());
        output.writeZero(4 * Float.BYTES);
        output.writeFloatLE(packet.yaw()).writeFloatLE(packet.yaw()).writeFloatLE(packet.yaw());
        BedrockBinary.writeUnsignedVarInt(output, 1);
        BedrockBinary.writeString(output, "minecraft:health");
        output.writeFloatLE(0).writeFloatLE(packet.health()).writeFloatLE(packet.maxHealth());

        writeMobMetadata(output, packet.width(), packet.height(), packet.baby(), packet.inLove(), packet.ownerId());
        output.writeZero(3);
        output.writeBoolean(false);
        return output;
    }

    private static void writeMobMetadata(ByteBuf output, float width, float height, boolean baby, boolean inLove, long ownerId) {
        BedrockBinary.writeUnsignedVarInt(output, ownerId == 0 ? 4 : 5);
        writeActorDataHeader(output, 0, 7);
        long flags = (1L << 35) | (1L << 48) | (1L << 49);
        if (baby) flags |= 1L << 11;
        if (inLove) flags |= 1L << 7;
        BedrockBinary.writeVarLong(output, flags);
        if (ownerId != 0) {
            writeActorDataHeader(output, 5, 7);
            BedrockBinary.writeVarLong(output, ownerId);
        }
        writeActorDataHeader(output, 38, 3);
        output.writeFloatLE(baby ? 0.5F : 1.0F);
        writeActorDataHeader(output, 53, 3);
        output.writeFloatLE(width);
        writeActorDataHeader(output, 54, 3);
        output.writeFloatLE(height);
    }

    private static ByteBuf encodeMoveActorAbsolute(MoveActorAbsolutePacket packet) {
        ByteBuf output = Unpooled.buffer();
        BedrockBinary.writeUnsignedVarLong(output, packet.runtimeId());
        output.writeByte(packet.grounded() ? 1 : 0);
        output.writeFloatLE(packet.x()).writeFloatLE(packet.y()).writeFloatLE(packet.z());
        int angle = (int) (packet.yaw() * 256 / 360);
        output.writeByte(0).writeByte(angle).writeByte(angle);
        return output;
    }

    private static ByteBuf encodeAddPlayer(AddPlayerPacket packet) {
        ByteBuf output = Unpooled.buffer(124);
        BedrockBinary.writeUuid(output, packet.uuid());
        BedrockBinary.writeString(output, packet.username());
        BedrockBinary.writeUnsignedVarLong(output, packet.runtimeId());
        BedrockBinary.writeString(output, "");
        output.writeFloatLE(packet.x()).writeFloatLE(packet.y()).writeFloatLE(packet.z());
        output.writeZero(3 * Float.BYTES);
        output.writeFloatLE(packet.pitch()).writeFloatLE(packet.yaw()).writeFloatLE(packet.headYaw());
        BedrockInventoryCodec.writeStack(output, packet.heldItem());
        BedrockBinary.writeVarInt(output, packet.gameMode());
        writePlayerMetadata(output, packet.metadata());
        output.writeLongLE(packet.uniqueId());
        output.writeByte(1);
        output.writeByte(0);
        BedrockBinary.writeUnsignedVarInt(output, 1);
        output.writeShortLE(1);
        output.writeIntLE(0).writeIntLE(0);
        output.writeFloatLE(0.05F).writeFloatLE(1.0F).writeFloatLE(0.1F);
        BedrockBinary.writeUnsignedVarInt(output, 0);
        output.writeBoolean(false);
        BedrockBinary.writeString(output, "");
        output.writeIntLE(UNKNOWN_BUILD_PLATFORM);
        return output;
    }

    private static ByteBuf encodePlayerList(PlayerListPacket packet) {
        ByteBuf output = Unpooled.buffer();
        BedrockBinary.writeUnsignedVarInt(output, packet.entries().size());
        for (PlayerListPacket.Entry entry : packet.entries()) {
            BedrockBinary.writeUnsignedVarInt(output, packet.adding() ? 1 : 0);
            output.writeByte(packet.adding() ? 0 : 1);
            BedrockBinary.writeUuid(output, entry.uuid());
            if (packet.adding()) {
                BedrockBinary.writeVarLong(output, entry.uniqueId());
                BedrockBinary.writeString(output, entry.username());
                BedrockBinary.writeString(output, entry.xuid());
                BedrockBinary.writeString(output, "");
                BedrockBinary.writeString(output, "");
                output.writeIntLE(UNKNOWN_BUILD_PLATFORM);
                writePlayerSkin(output, entry.uuid(), entry.skin());
                output.writeZero(3);
                output.writeInt(0xFFFFFFFF);
            }
        }
        return output;
    }

    private static void writePlayerSkin(ByteBuf output, UUID uuid, PlayerSkinPacket.Skin skin) {
        String skinId = skin == null ? uuid + "_Custom" : skin.id;
        boolean slim = skin != null && skin.slim;
        BedrockBinary.writeString(output, skinId);
        String model = skin == null ? "geometry.humanoid.custom" : skin.appearance.model();
        BedrockBinary.writeString(output, "{\"geometry\":{\"default\":\"" + model + "\"}}");
        output.writeIntLE(skin == null ? 64 : skin.width).writeIntLE(skin == null ? 64 : skin.height);
        if (skin == null) BedrockBinary.writeByteArray(output, DEFAULT_PLAYER_SKIN);
        else skin.writePixels(output);
        output.writeByte(0);
        if (skin == null) output.writeIntLE(0).writeIntLE(0).writeByte(0);
        else skin.writeCape(output);
        BedrockBinary.writeString(output, skin == null ? "{}" : skin.appearance.geometry());
        BedrockBinary.writeString(output, BedrockProtocol.MINECRAFT_VERSION);
        BedrockBinary.writeString(output, "");
        BedrockBinary.writeString(output, skin != null && skin.hasCape() ? skinId + "_cape" : "");
        BedrockBinary.writeString(output, skinId);
        output.writeByte(slim ? 0 : 1);
        output.writeInt(0xFFFFFFFF);
        var pieces = skin == null ? List.<SkinPolicy.Piece>of() : skin.appearance.pieces();
        BedrockBinary.writeUnsignedVarInt(output, pieces.size());
        for (var piece : pieces) piece.write(output);
        output.writeByte(0);
        output.writeBoolean(false).writeBoolean(!pieces.isEmpty()).writeZero(3);
        BedrockBinary.writeString(output, "unset");
        output.writeByte(0);
    }

    private static byte[] createDefaultPlayerSkin() {
        byte[] pixels = new byte[64 * 64 * 4];
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                int colour;
                if (y < 16 && x < 32) colour = 0xC28C68;
                else if (y >= 16 && y < 32 && x < 56) colour = x < 16 ? 0x283B4B : 0x3C7A91;
                else if (y >= 48 && x >= 16 && x < 48) colour = x < 32 ? 0x283B4B : 0x3C7A91;
                else continue;
                if (y == 11 && (x == 10 || x == 13)) colour = 0x252830;
                int offset = (y * 64 + x) * 4;
                pixels[offset] = (byte) (colour >>> 16);
                pixels[offset + 1] = (byte) (colour >>> 8);
                pixels[offset + 2] = (byte) colour;
                pixels[offset + 3] = (byte) 0xFF;
            }
        }
        return pixels;
    }

    private static PacketViolationWarningPacket decodePacketViolationWarning(ByteBuf payload) {
        var warning = new PacketViolationWarningPacket(
                BedrockBinary.readVarInt(payload), BedrockBinary.readVarInt(payload),
                BedrockBinary.readVarInt(payload), BedrockBinary.readString(payload, 4096));
        requireFullyRead(payload, "PacketViolationWarning");
        return warning;
    }

    private static TextPacket decodeText(ByteBuf payload) {
        readFlag(payload);
        int category = BedrockBinary.readUnsignedVarInt(payload);
        int type = payload.readUnsignedByte();
        if ((category != 1 || type != 1) && (category != 2 || type != 2) && (category != 0 || type != 0)) return null;
        String source = type == 1 ? BedrockBinary.readString(payload, 256) : "";
        String message = BedrockBinary.readString(payload, MAX_TEXT_BYTES);
        List<String> parameters = new ArrayList<>(4);
        if (type == 2) {
            int count = BedrockBinary.readUnsignedVarInt(payload);
            if (count < 0 || count > 4) throw new IllegalArgumentException("Invalid text parameter count");
            for (int i = 0; i < count; i++) parameters.add(BedrockBinary.readString(payload, MAX_TEXT_BYTES));
            readFlag(payload);
        }
        String xuid = BedrockBinary.readString(payload, 64);
        BedrockBinary.readString(payload, 256);
        if (readFlag(payload)) BedrockBinary.readString(payload, MAX_TEXT_BYTES);
        requireFullyRead(payload, "Text");
        return new TextPacket(switch (type) {
                    case 1 -> TextPacket.Type.CHAT;
                    case 2 -> TextPacket.Type.TRANSLATION;
                    default -> TextPacket.Type.RAW;
                },
                source, message, parameters, xuid);
    }

    private static ByteBuf encodeText(TextPacket packet) {
        ByteBuf output = Unpooled.buffer();
        boolean chat = packet.type() == TextPacket.Type.CHAT;
        boolean translation = packet.type() == TextPacket.Type.TRANSLATION;
        int mode = chat ? 1 : translation ? 2 : 0;
        output.writeBoolean(translation);
        BedrockBinary.writeUnsignedVarInt(output, mode);
        output.writeByte(mode);
        if (chat) BedrockBinary.writeString(output, packet.source());
        BedrockBinary.writeString(output, packet.message());
        if (translation) {
            BedrockBinary.writeUnsignedVarInt(output, packet.parameters().size());
            for (String parameter : packet.parameters()) BedrockBinary.writeString(output, parameter);
            output.writeBoolean(false);
        }
        BedrockBinary.writeString(output, packet.xuid());
        BedrockBinary.writeString(output, "");
        output.writeBoolean(false);
        return output;
    }

    private static void writeActorDataHeader(ByteBuf output, int key, int type) {
        BedrockBinary.writeUnsignedVarInt(output, key);
        BedrockBinary.writeUnsignedVarInt(output, type);
        output.writeByte(type);
    }

    private static ByteBuf encodePlayerAttributes(PlayerAttributesPacket packet) {
        ByteBuf output = Unpooled.buffer(96);
        BedrockBinary.writeUnsignedVarLong(output, packet.runtimeEntityId());
        BedrockBinary.writeUnsignedVarInt(output, packet.includeMovement() ? 5 : 4);
        float maxHealth = 20;
        writeAttribute(output, "minecraft:health", maxHealth, packet.health(), maxHealth);
        writeAttribute(output, "minecraft:player.hunger", 20, packet.hunger().food(), 20);
        writeAttribute(output, "minecraft:player.saturation", 20, packet.hunger().saturation(), 5);
        writeAttribute(output, "minecraft:player.exhaustion", 4, packet.hunger().exhaustion(), 0);
        if (packet.includeMovement()) writeAttribute(output, "minecraft:movement", 1024.0F, packet.speed(), 0.1F);
        BedrockBinary.writeUnsignedVarLong(output, packet.tick());
        return output;
    }

    private static void writeAttribute(ByteBuf output, String name, float max, float value, float defaultValue) {
        output.writeFloatLE(0).writeFloatLE(max).writeFloatLE(value);
        output.writeFloatLE(0).writeFloatLE(max).writeFloatLE(defaultValue);
        BedrockBinary.writeString(output, name);
        BedrockBinary.writeUnsignedVarInt(output, 0);
    }

    private static ByteBuf encodeStartGame(StartGamePacket packet) {
        ByteBuf output = Unpooled.buffer(512);

        BedrockBinary.writeVarLong(output, packet.uniqueEntityId());
        BedrockBinary.writeUnsignedVarLong(output, packet.runtimeEntityId());
        BedrockBinary.writeVarInt(output, packet.playerGameType());

        output.writeFloatLE(packet.positionX());
        output.writeFloatLE(packet.positionY());
        output.writeFloatLE(packet.positionZ());
        output.writeFloatLE(packet.pitch());
        output.writeFloatLE(packet.yaw());

        writeLevelSettings(output, packet.settings());

        BedrockBinary.writeString(output, packet.levelId());
        BedrockBinary.writeString(output, packet.levelName());
        BedrockBinary.writeString(output, packet.templateContentIdentity());
        output.writeBoolean(packet.trial());

        BedrockBinary.writeVarInt(output, packet.movementSettings().rewindHistorySize());
        output.writeBoolean(packet.movementSettings().serverAuthoritativeBlockBreaking());

        output.writeLongLE(packet.currentTick());
        BedrockBinary.writeVarInt(output, packet.enchantmentSeed());

        BedrockBinary.writeUnsignedVarInt(output, 0);

        BedrockBinary.writeString(output, packet.multiplayerCorrelationId());
        output.writeBoolean(packet.inventoriesServerAuthoritative());
        BedrockBinary.writeString(output, packet.serverVersion());
        output.writeBytes(packet.playerPropertyDataNbt());
        output.writeLongLE(packet.blockRegistryChecksum());
        BedrockBinary.writeUuid(output, packet.worldTemplateId());
        output.writeBoolean(packet.clientSideGeneration());
        output.writeBoolean(packet.blockNetworkIdsHashed());

        output.writeBoolean(packet.networkPermissions().serverAuthoritativeSounds());

        output.writeBoolean(false);

        BedrockBinary.writeString(output, packet.telemetry().serverId());
        BedrockBinary.writeString(output, packet.telemetry().scenarioId());
        BedrockBinary.writeString(output, packet.telemetry().worldId());
        BedrockBinary.writeString(output, packet.telemetry().ownerId());
        return output;
    }

    private static void writeLevelSettings(ByteBuf output, StartGamePacket.LevelSettings settings) {
        output.writeLongLE(settings.seed());
        output.writeShortLE(settings.spawnBiomeType());
        BedrockBinary.writeString(output, settings.customBiomeName());
        BedrockBinary.writeVarInt(output, settings.dimensionId());
        BedrockBinary.writeVarInt(output, settings.generatorId());
        BedrockBinary.writeVarInt(output, settings.levelGameType());
        output.writeBoolean(settings.hardcore());
        BedrockBinary.writeVarInt(output, settings.difficulty());
        BedrockBinary.writeBlockPosition(output, settings.spawnX(), settings.spawnY(), settings.spawnZ());
        output.writeBoolean(settings.achievementsDisabled());
        BedrockBinary.writeVarInt(output, settings.editorWorldType());
        output.writeBoolean(settings.createdInEditor());
        output.writeBoolean(settings.exportedFromEditor());
        output.writeByte(0);
        BedrockBinary.writeVarInt(output, settings.dayCycleStopTime());
        BedrockBinary.writeUnsignedVarInt(output, settings.educationEditionOffers());
        output.writeBoolean(settings.educationFeaturesEnabled());
        BedrockBinary.writeString(output, settings.educationProductionId());
        output.writeFloatLE(settings.rainLevel());
        output.writeFloatLE(settings.lightningLevel());
        output.writeBoolean(settings.platformLockedContentConfirmed());
        output.writeBoolean(settings.multiplayerGame());
        output.writeBoolean(settings.broadcastingToLan());
        BedrockBinary.writeVarInt(output, settings.xboxLiveBroadcastMode());
        BedrockBinary.writeVarInt(output, settings.platformBroadcastMode());
        output.writeBoolean(settings.commandsEnabled());
        output.writeBoolean(settings.texturePacksRequired());

        BedrockBinary.writeUnsignedVarInt(output, 0);

        output.writeIntLE(0);
        output.writeBoolean(settings.experimentsPreviouslyToggled());

        output.writeBoolean(settings.bonusChestEnabled());
        output.writeBoolean(settings.startingWithMap());
        output.writeByte(settings.defaultPlayerPermission());
        output.writeIntLE(settings.serverChunkTickRange());
        output.writeBoolean(settings.behaviorPackLocked());
        output.writeBoolean(settings.resourcePackLocked());
        output.writeBoolean(settings.fromLockedWorldTemplate());
        output.writeBoolean(settings.usingMsaGamertagsOnly());
        output.writeBoolean(settings.fromWorldTemplate());
        output.writeBoolean(settings.worldTemplateOptionLocked());
        output.writeBoolean(settings.onlySpawningV1Villagers());
        output.writeBoolean(settings.disablingPersonas());
        output.writeBoolean(settings.disablingCustomSkins());
        output.writeBoolean(settings.emoteChatMuted());
        BedrockBinary.writeString(output, settings.vanillaVersion());
        output.writeIntLE(settings.limitedWorldWidth());
        output.writeIntLE(settings.limitedWorldHeight());
        output.writeBoolean(settings.netherType());
        BedrockBinary.writeString(output, settings.educationSharedUriButtonName());
        BedrockBinary.writeString(output, settings.educationSharedUri());

        Boolean experimentalGameplay = settings.forceExperimentalGameplay();
        output.writeBoolean(experimentalGameplay != null);
        if (experimentalGameplay != null) {
            output.writeBoolean(experimentalGameplay);
        }

        output.writeByte(settings.chatRestrictionLevel());
        output.writeBoolean(settings.disablingPlayerInteractions());
        BedrockBinary.writeVarInt(output, settings.serverEditorConnectionPolicy());
        output.writeBoolean(settings.allowAnonymousBlockDropsInEditorWorlds());
    }

    private static ByteBuf encodeNetworkChunkPublisherUpdate(NetworkChunkPublisherUpdatePacket packet) {
        ByteBuf output = Unpooled.buffer(32);
        BedrockBinary.writeBlockPosition(output, packet.blockX(), packet.blockY(), packet.blockZ());
        BedrockBinary.writeUnsignedVarInt(output, packet.radiusBlocks());

        output.writeIntLE(0);
        return output;
    }

    private static ByteBuf encodeLevelChunk(LevelChunkPacket packet) {
        ByteBuf output = Unpooled.buffer(64 + packet.data().length);
        BedrockBinary.writeVarInt(output, packet.chunkX());
        BedrockBinary.writeVarInt(output, packet.chunkZ());
        BedrockBinary.writeVarInt(output, packet.dimension());
        BedrockBinary.writeUnsignedVarInt(output, packet.subChunkCount());

        output.writeBoolean(packet.clientRequestSubChunkLimit() != null);
        if (packet.clientRequestSubChunkLimit() != null) {
            BedrockBinary.writeVarInt(output, packet.clientRequestSubChunkLimit());
        }

        output.writeBoolean(packet.cacheEnabled());

        BedrockBinary.writeUnsignedVarInt(output, packet.cacheBlobIds().size());
        for (long blobId : packet.cacheBlobIds()) output.writeLongLE(blobId);

        BedrockBinary.writeByteArray(output, packet.data());
        output.writeBoolean(false);
        return output;
    }

    private static void writeBlockPosition(ByteBuf output, BedrockBinary.BlockPosition position) {
        BedrockBinary.writeBlockPosition(output, position.x(), position.y(), position.z());
    }

    private static void requireFullyRead(ByteBuf payload, String packetName) {
        if (payload.isReadable()) {
            throw new IllegalArgumentException(
                    "Trailing bytes in " + packetName + ": " + payload.readableBytes()
            );
        }
    }

    private static String readLittleEndianLengthString(ByteBuf buffer, int maxLength, String description) {
        if (buffer.readableBytes() < Integer.BYTES) {
            throw new IllegalArgumentException("Truncated " + description + " length");
        }
        long unsignedLength = buffer.readUnsignedIntLE();
        if (unsignedLength > maxLength || unsignedLength > buffer.readableBytes()) {
            throw new IllegalArgumentException("Invalid " + description + " length " + unsignedLength);
        }
        return BedrockBinary.readUtf8(buffer, (int) unsignedLength, maxLength);
    }
}
