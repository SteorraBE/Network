package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockBinary;
import com.jaiden.steorra.api.nbt.CompoundTag;
import com.jaiden.steorra.api.nbt.NbtFormat;
import com.jaiden.steorra.api.nbt.NbtIo;
import com.jaiden.steorra.api.nbt.ListTag;
import com.jaiden.steorra.api.nbt.NbtType;
import com.jaiden.steorra.api.nbt.StringTag;
import com.jaiden.steorra.api.item.ItemMetadata;
import com.jaiden.steorra.api.item.ItemMetadataCodec;
import com.jaiden.steorra.api.item.NativeItemRegistry;
import com.jaiden.steorra.core.gameplay.Crop;
import com.jaiden.steorra.core.gameplay.WheatFarming;
import com.jaiden.steorra.core.player.BuildingHotbar;
import com.jaiden.steorra.core.player.ItemRegistry;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufInputStream;
import io.netty.buffer.Unpooled;

import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

final class BedrockInventoryCodec {
    private static final int NORMAL_TRANSACTION = 0;
    private static final int USE_ITEM_TRANSACTION = 2;
    private static final int USE_ITEM_ON_ACTOR_TRANSACTION = 3;
    private static final int ATTACK_ACTOR = 1;
    private static final int RELEASE_ITEM_TRANSACTION = 4;
    private static final int MAX_ITEM_DATA = 128 * 1024;
    private static final Set<Integer> DURABLE_ITEM_IDS = ItemRegistry.MATERIALS.stream()
            .filter(material -> material.maxDurability() > 0).map(BuildingHotbar.Material::itemId)
            .collect(Collectors.toUnmodifiableSet());

    private BedrockInventoryCodec() {}

    static ByteBuf enchantOptions(BedrockInventory.EnchantOptions packet) {
        ByteBuf output = Unpooled.buffer();
        BedrockBinary.writeUnsignedVarInt(output, packet.options().size());
        for (var option : packet.options()) {
            output.writeByte(option.requiredLevel()).writeIntLE(0);
            BedrockBinary.writeUnsignedVarInt(output, option.enchants().size());
            for (var enchant : option.enchants()) output.writeByte(enchant.id()).writeByte(enchant.level());
            output.writeByte(0).writeByte(0);
            BedrockBinary.writeString(output, option.name());
            BedrockBinary.writeUnsignedVarInt(output, option.networkId());
        }
        return output;
    }

    static ByteBuf registry() {
        return registry(NativeItemRegistry.global());
    }

    static ByteBuf registry(NativeItemRegistry nativeRegistry) {
        ByteBuf output = Unpooled.buffer();
        var nativeItems = nativeRegistry.entries();
        BedrockBinary.writeUnsignedVarInt(output, ItemRegistry.MATERIALS.size() + nativeItems.size());
        for (var material : ItemRegistry.MATERIALS) {
            BedrockBinary.writeString(output, material.identifier());
            output.writeShortLE(material.itemId());
            output.writeBoolean(false);
            var crop = Crop.fromSeed(material.identifier());
            boolean componentsPresent = material.edible() || crop != null;
            BedrockBinary.writeVarInt(output, componentsPresent ? 0 : 2);
            if (componentsPresent) {
                var components = CompoundTag.builder();
                if (material.edible()) {
                    var food = CompoundTag.builder().putBoolean("can_always_eat", false)
                            .putInt("nutrition", material.nutrition())
                            .putFloat("saturation_modifier", material.saturation() / (2 * material.nutrition())).build();
                    components.put("minecraft:food", food)
                            .putInt("minecraft:use_duration", material.identifier().equals("minecraft:dried_kelp") ? 16 : 32);
                }
                if (crop != null) {
                    var soils = new ListTag(NbtType.STRING, List.of(new StringTag(WheatFarming.FARMLAND),
                            new StringTag("minecraft:grass_block"), new StringTag("minecraft:dirt")));
                    components.put("minecraft:seed", CompoundTag.builder().putString("crop_result", crop.block)
                            .put("plant_at", soils).putBoolean("plant_at_any_solid_surface", false)
                            .putString("plant_at_face", "up").build());
                }
                output.writeBytes(NbtIo.writeUnnamed(CompoundTag.builder().put("components", components.build()).build(),
                        NbtFormat.NETWORK));
            } else {
                output.writeByte(10).writeByte(0).writeByte(0);
            }
        }
        for (var item : nativeItems) {
            BedrockBinary.writeString(output, item.identifier());
            output.writeShortLE(item.runtimeId()).writeBoolean(true);
            BedrockBinary.writeVarInt(output, 1);
            var components = CompoundTag.builder()
                    .putString("minecraft:icon", "steorra_placeholder")
                    .putInt("minecraft:max_stack_size", item.maxStackSize()).build();
            output.writeBytes(NbtIo.writeUnnamed(CompoundTag.builder().put("components", components).build(),
                    NbtFormat.NETWORK));
        }
        return output;
    }

    static ByteBuf content(BedrockInventory.Content packet) {
        ByteBuf output = Unpooled.buffer();
        BedrockBinary.writeUnsignedVarInt(output, packet.id());
        BedrockBinary.writeUnsignedVarInt(output, packet.items().size());
        for (var item : packet.items()) writeStack(output, item);
        output.writeByte(packet.name()).writeBoolean(false);
        writeStack(output, BedrockInventory.ItemStack.EMPTY);
        return output;
    }

    static ByteBuf craftingData(BedrockInventory.CraftingData packet) {
        ByteBuf output = Unpooled.buffer();
        var shaped = packet.recipes().stream().filter(recipe -> recipe.width() > 0).toList();
        var shapeless = packet.recipes().stream().filter(recipe -> recipe.width() == 0).toList();
        writeRecipes(output, shaped, packet.firstNetworkId());
        writeRecipes(output, shapeless, packet.firstNetworkId() + shaped.size());
        return output.writeZero(9).writeBoolean(packet.firstNetworkId() == 1);
    }

    private static void writeRecipes(ByteBuf output, List<BedrockInventory.Recipe> recipes, int networkId) {
        BedrockBinary.writeUnsignedVarInt(output, recipes.size());
        for (var recipe : recipes) {
            BedrockBinary.writeString(output, recipe.id());
            if (recipe.width() > 0) {
                BedrockBinary.writeVarInt(output, recipe.width());
                BedrockBinary.writeVarInt(output, recipe.height());
            }
            BedrockBinary.writeUnsignedVarInt(output, recipe.ingredients().size());
            for (String ingredient : recipe.ingredients()) {
                if (ingredient.isEmpty()) {
                    BedrockBinary.writeUnsignedVarInt(output, 0);
                    BedrockBinary.writeVarInt(output, 32767);
                } else if (ingredient.startsWith("#")) {
                    BedrockBinary.writeUnsignedVarInt(output, 1);
                    BedrockBinary.writeString(output, "item_tag");
                    BedrockBinary.writeString(output, ingredient.substring(1));
                    BedrockBinary.writeVarInt(output, 32767);
                } else {
                    BedrockBinary.writeUnsignedVarInt(output, 1);
                    BedrockBinary.writeString(output, "name");
                    BedrockBinary.writeString(output, ingredient);
                    BedrockBinary.writeVarInt(output, 0);
                }
                BedrockBinary.writeVarInt(output, ingredient.isEmpty() ? 0 : 1);
            }
            BedrockBinary.writeUnsignedVarInt(output, 1);
            writeCreativeStack(output, recipe.result());
            BedrockBinary.writeUuid(output, java.util.UUID.nameUUIDFromBytes(
                    recipe.id().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            BedrockBinary.writeString(output, "crafting_table");
            BedrockBinary.writeVarInt(output, 0);
            if (recipe.width() > 0) output.writeBoolean(true);
            output.writeBoolean(true);
            BedrockBinary.writeVarInt(output, 1);
            output.writeBoolean(false);
            BedrockBinary.writeUnsignedVarInt(output, networkId++);
        }
    }

    static ByteBuf armor(BedrockInventory.ArmorEquipment packet) {
        ByteBuf output = Unpooled.buffer();
        BedrockBinary.writeUnsignedVarLong(output, packet.actorId());
        for (var item : packet.items()) writeStack(output, item);
        writeStack(output, BedrockInventory.ItemStack.EMPTY);
        return output;
    }

    static ByteBuf furnaceProperty(BedrockInventory.FurnaceProperty packet) {
        ByteBuf output = Unpooled.buffer(12).writeByte(packet.window());
        BedrockBinary.writeVarInt(output, packet.key());
        BedrockBinary.writeVarInt(output, packet.value());
        return output;
    }

    static ByteBuf screenOptions(BedrockInventory.ScreenOptions options) {
        ByteBuf output = Unpooled.buffer(5);
        BedrockBinary.writeVarInt(output, options.leftTab());
        BedrockBinary.writeVarInt(output, options.rightTab());
        output.writeBoolean(options.filtering());
        BedrockBinary.writeVarInt(output, options.inventoryLayout());
        BedrockBinary.writeVarInt(output, options.craftingLayout());
        return output;
    }

    static ByteBuf creativeContent(BedrockInventory.CreativeContent packet) {
        ByteBuf output = Unpooled.buffer();
        var icons = new EnumMap<CreativeGroup, BedrockInventory.ItemStack>(CreativeGroup.class);
        for (var item : packet.items()) {
            var group = CreativeGroup.forItem(item.itemId());
            icons.putIfAbsent(group, group.label.isEmpty() ? BedrockInventory.ItemStack.EMPTY : item);
        }
        int[] indices = new int[CreativeGroup.values().length];
        BedrockBinary.writeUnsignedVarInt(output, icons.size());
        int index = 0;
        for (var entry : icons.entrySet()) {
            var group = entry.getKey();
            indices[group.ordinal()] = index++;
            output.writeByte(group.tab.id);
            BedrockBinary.writeString(output, group.label);
            writeCreativeStack(output, entry.getValue());
        }
        BedrockBinary.writeUnsignedVarInt(output, packet.items().size());
        int netId = 1;
        for (var item : packet.items()) {
            BedrockBinary.writeUnsignedVarInt(output, netId++);
            writeCreativeStack(output, item);
            BedrockBinary.writeUnsignedVarInt(output, indices[CreativeGroup.forItem(item.itemId()).ordinal()]);
        }
        return output;
    }

    private static void writeCreativeStack(ByteBuf output, BedrockInventory.ItemStack item) {
        BedrockBinary.writeVarInt(output, item.itemId());
        output.writeShortLE(item.count());
        BedrockBinary.writeUnsignedVarInt(output, item.metadata());
        BedrockBinary.writeVarInt(output, item.blockRuntimeId());
        writeStackData(output, item);
    }

    static ByteBuf abilities(BedrockInventory.Abilities packet) {
        ByteBuf output = Unpooled.buffer();
        output.writeLongLE(packet.entityUniqueId());
        output.writeByte(packet.operator() ? 2 : 1).writeByte(packet.operator() ? 2 : 0);
        output.writeByte(1).writeShortLE(1);
        int interaction = 0x3F;
        int flying = 1 << 9;
        int creative = (1 << 8) | (1 << 10) | (1 << 11);
        int speedValues = (1 << 13) | (1 << 14) | (1 << 19);
        int noClip = 1 << 17;
        int operator = 1 << 6;
        int values = speedValues | switch (packet.gameMode()) {
            case 1 -> interaction | creative | (packet.flying() ? flying : 0);
            case 2 -> interaction & ~3;
            case 6 -> noClip | flying | (1 << 8) | (1 << 10);
            default -> interaction;
        };
        if (packet.operator()) values |= operator;
        output.writeIntLE(interaction | flying | creative | speedValues | noClip | operator);
        output.writeIntLE(values);
        output.writeFloatLE(0.05F).writeFloatLE(1.0F).writeFloatLE(0.1F);
        return output;
    }

    static ByteBuf cursor(BedrockInventory.CursorItem packet) {
        return slot(BedrockInventory.UI_WINDOW, BedrockInventory.CURSOR_SLOT, BedrockInventory.CURSOR_CONTAINER,
                packet.item());
    }

    static ByteBuf hotbar(BedrockInventory.HotbarItem packet) {
        return slot(BedrockInventory.PLAYER_INVENTORY, packet.slot(), BedrockInventory.COMBINED_HOTBAR_AND_INVENTORY,
                packet.item());
    }

    static ByteBuf uiItem(BedrockInventory.UiItem packet) {
        int name = switch (packet.slot()) {
            case 1, 2 -> packet.slot() - 1;
            case 14, 15 -> packet.slot() + 8;
            default -> packet.slot() >= BedrockInventory.HAND_GRID && packet.slot() < BedrockInventory.TABLE_GRID + 9
                    ? BedrockInventory.CRAFTING_INPUT_CONTAINER : BedrockInventory.CURSOR_CONTAINER;
        };
        return slot(BedrockInventory.UI_WINDOW, packet.slot(), name, packet.item());
    }

    private static ByteBuf slot(int containerId, int index, int containerName, BedrockInventory.ItemStack item) {
        ByteBuf output = Unpooled.buffer();
        BedrockBinary.writeUnsignedVarInt(output, containerId);
        BedrockBinary.writeUnsignedVarInt(output, index);
        output.writeBoolean(true).writeByte(containerName).writeBoolean(false);
        output.writeBoolean(false);
        writeStack(output, item);
        return output;
    }

    static ByteBuf openInventory(BedrockInventory.OpenPlayerInventory packet) {
        ByteBuf output = Unpooled.buffer();
        output.writeByte(packet.id()).writeByte(packet.type());
        BedrockBinary.writeVarInt(output, packet.position().x());
        BedrockBinary.writeVarInt(output, packet.position().y());
        BedrockBinary.writeVarInt(output, packet.position().z());
        BedrockBinary.writeVarLong(output, packet.entityId());
        return output;
    }

    static BedrockInventory.CloseContainer closeContainer(ByteBuf input) {
        return new BedrockInventory.CloseContainer(input.readUnsignedByte(), input.readUnsignedByte(), input.readBoolean());
    }

    static ByteBuf sign(BedrockInventory.SignData sign) {
        var pos = sign.position();
        var output = Unpooled.buffer();
        BedrockBinary.writeBlockPosition(output, pos.x(), pos.y(), pos.z());
        var tag = CompoundTag.builder().putString("id", "Sign").putBoolean("isMovable", true)
                .putInt("x", pos.x()).putInt("y", pos.y()).putInt("z", pos.z())
                .put("FrontText", signSide(sign.text())).put("BackText", signSide("")).build();
        return output.writeBytes(NbtIo.writeUnnamed(tag, NbtFormat.NETWORK));
    }

    private static CompoundTag signSide(String text) {
        return CompoundTag.builder().putString("Text", text).putInt("SignTextColor", 0xff000000)
                .putBoolean("IgnoreLighting", false).putBoolean("PersistFormatting", false).build();
    }

    static ByteBuf blockEntity(BedrockBinary.BlockPosition position, String type) {
        return blockEntity(position, type, null, false);
    }

    static ByteBuf blockEntity(BedrockBinary.BlockPosition position, String type,
                               BedrockBinary.BlockPosition partner, boolean lead) {
        ByteBuf output = Unpooled.buffer();
        BedrockBinary.writeBlockPosition(output, position.x(), position.y(), position.z());
        var tag = CompoundTag.builder().putString("id", type).putBoolean("isMovable", true)
                .putInt("x", position.x()).putInt("y", position.y()).putInt("z", position.z());
        if (partner != null) tag.putInt("pairx", partner.x()).putInt("pairz", partner.z()).putBoolean("pairlead", lead);
        return output.writeBytes(NbtIo.writeUnnamed(tag.build(), NbtFormat.NETWORK));
    }

    static ByteBuf addItem(BedrockInventory.AddItem packet) {
        ByteBuf output = Unpooled.buffer();
        BedrockBinary.writeVarLong(output, packet.id());
        BedrockBinary.writeUnsignedVarLong(output, packet.id());
        writeStack(output, packet.item());
        output.writeFloatLE(packet.x()).writeFloatLE(packet.y()).writeFloatLE(packet.z());
        output.writeFloatLE(packet.velocityX()).writeFloatLE(packet.velocityY()).writeFloatLE(packet.velocityZ());
        BedrockBinary.writeUnsignedVarInt(output, 0);
        return output.writeBoolean(false);
    }

    static ByteBuf takeItem(BedrockInventory.TakeItem packet) {
        ByteBuf output = Unpooled.buffer();
        BedrockBinary.writeUnsignedVarLong(output, packet.itemId());
        BedrockBinary.writeUnsignedVarLong(output, packet.playerId());
        return output;
    }

    static ByteBuf closeContainer(BedrockInventory.CloseContainer packet) {
        return Unpooled.buffer(3).writeByte(packet.id()).writeByte(packet.type()).writeBoolean(packet.initiatedByServer());
    }

    static BedrockInventory.Equipment equipment(ByteBuf input) {
        return new BedrockInventory.Equipment(BedrockBinary.readUnsignedVarLong(input),
                readStack(input), input.readUnsignedByte(), input.readUnsignedByte(), input.readUnsignedByte());
    }

    static ByteBuf equipment(BedrockInventory.Equipment packet) {
        ByteBuf output = Unpooled.buffer();
        BedrockBinary.writeUnsignedVarLong(output, packet.actorId());
        writeStack(output, packet.item());
        output.writeByte(packet.inventorySlot()).writeByte(packet.hotbarSlot()).writeByte(packet.container());
        return output;
    }

    static BedrockInventory.Selection selection(ByteBuf input) {
        return new BedrockInventory.Selection(
                BedrockBinary.readUnsignedVarInt(input), input.readUnsignedByte(), input.readBoolean());
    }

    static ByteBuf selection(BedrockInventory.Selection packet) {
        ByteBuf output = Unpooled.buffer();
        BedrockBinary.writeUnsignedVarInt(output, packet.slot());
        output.writeByte(packet.container()).writeBoolean(packet.select());
        return output;
    }

    static BedrockPacket transaction(ByteBuf input) {
        skipLegacySlots(input);
        int type = BedrockBinary.readUnsignedVarInt(input);
        if (type == NORMAL_TRANSACTION) return new BedrockInventory.Transaction(null, true, actions(input, true));
        if (type == USE_ITEM_ON_ACTOR_TRANSACTION) {
            actions(input, false);
            long target = BedrockBinary.readUnsignedVarLong(input);
            int action = BedrockBinary.readVarInt(input);
            int slot = BedrockBinary.readVarInt(input);
            int hand = input.readUnsignedByte();
            int itemId = readStack(input).itemId();
            for (int i = 0; i < 6; i++)
                if (!Float.isFinite(input.readFloatLE())) throw new IllegalArgumentException("Invalid actor position");
            if (input.isReadable()) throw new IllegalArgumentException("Unexpected actor interaction data");
            return switch (action) {
                case ATTACK_ACTOR -> new BedrockInventory.Attack(target, slot, hand);
                case 0, 2 -> new BedrockInventory.ActorUse(target, slot, hand, itemId, action);
                default -> new BedrockInventory.Transaction(null, false);
            };
        }
        if (type == RELEASE_ITEM_TRANSACTION) {
            actions(input, false);
            int action = BedrockBinary.readVarInt(input);
            int slot = BedrockBinary.readVarInt(input);
            readStack(input);
            input.skipBytes(3 * Float.BYTES);
            int hand = input.readUnsignedByte();
            return new BedrockInventory.Transaction(null, false, List.of(),
                    action == 0 ? new BedrockInventory.ItemRelease(slot, hand) : null);
        }
        if (type != USE_ITEM_TRANSACTION) return new BedrockInventory.Transaction(null, type == 1);
        actions(input, false);
        return new BedrockInventory.Transaction(readUse(input), false);
    }

    static BedrockInventory.ItemUse packedUse(ByteBuf input) {
        skipLegacySlots(input);
        actions(input, false);
        return readUse(input);
    }

    static void writePackedUse(ByteBuf output, BedrockInventory.ItemUse packet) {
        BedrockBinary.writeVarInt(output, 0);
        output.writeBoolean(false).writeByte(0);
        BedrockBinary.writeVarInt(output, packet.action());
        output.writeByte(1);
        BedrockBinary.writeVarInt(output, packet.clickedBlock().x());
        BedrockBinary.writeVarInt(output, packet.clickedBlock().y());
        BedrockBinary.writeVarInt(output, packet.clickedBlock().z());
        output.writeByte(packet.face());
        BedrockBinary.writeVarInt(output, packet.slot());
        output.writeByte(packet.hand());
        writeStack(output, packet.item());
        output.writeZero(4 * Float.BYTES).writeFloatLE(packet.hitY()).writeFloatLE(0);
        BedrockBinary.writeUnsignedVarInt(output, 0);
        output.writeZero(2);
    }

    private static BedrockInventory.ItemUse readUse(ByteBuf input) {
        int action = BedrockBinary.readVarInt(input);
        input.readUnsignedByte();
        var target = BedrockBinary.readBlockPosition(input);
        int face = input.readUnsignedByte();
        int slot = BedrockBinary.readVarInt(input);
        int hand = input.readUnsignedByte();
        var item = readStack(input);
        input.skipBytes(4 * Float.BYTES);
        float hitY = input.readFloatLE();
        input.skipBytes(Float.BYTES);
        BedrockBinary.readUnsignedVarInt(input);
        input.skipBytes(2);
        return new BedrockInventory.ItemUse(action, target, face, slot, hand, item, hitY);
    }

    private static void skipLegacySlots(ByteBuf input) {
        BedrockBinary.readVarInt(input);
        if (!input.readBoolean()) return;
        int sets = count(input, 100);
        for (int i = 0; i < sets; i++) {
            input.readUnsignedByte();
            input.skipBytes(count(input, 256));
        }
    }

    private static List<BedrockInventory.Action> actions(ByteBuf input, boolean capture) {
        int actions = count(input, 100);
        List<BedrockInventory.Action> result = capture ? new ArrayList<>(actions) : List.of();
        for (int i = 0; i < actions; i++) {
            int source = BedrockBinary.readUnsignedVarInt(input);
            Integer container = input.readBoolean() ? (int) input.readByte() : null;
            if (input.readBoolean()) BedrockBinary.readUnsignedVarInt(input);
            int slot = BedrockBinary.readUnsignedVarInt(input);
            var before = readStack(input);
            var after = readStackData(input);
            if (capture) result.add(new BedrockInventory.Action(source, container, slot, before, after.stack(), after.preview()));
        }
        return result;
    }

    private record StackData(BedrockInventory.ItemStack stack, BedrockInventory.Preview preview) {}

    static BedrockInventory.ItemStack readStack(ByteBuf input) {
        return readStackData(input).stack();
    }

    private static StackData readStackData(ByteBuf input) {
        int itemId = input.readShortLE();
        int stackSize = input.readUnsignedShortLE();
        int metadata = BedrockBinary.readUnsignedVarInt(input);
        if (input.readBoolean()) BedrockBinary.readVarInt(input);
        int blockRuntimeId = BedrockBinary.readUnsignedVarInt(input);
        int extraLength = count(input, MAX_ITEM_DATA);
        ByteBuf extra = input.readSlice(extraLength);
        var data = readItemData(extra);
        if (data.damage() < 0) throw new IllegalArgumentException("Invalid item metadata");
        var nativeItem = NativeItemRegistry.global().find(itemId);
        int damage = DURABLE_ITEM_IDS.contains(itemId) || data.metadata().maxDurability() > 0
                || nativeItem != null && ItemRegistry.MATERIALS.get(nativeItem.baseMaterialIndex()).maxDurability() > 0
                ? data.damage() : 0;
        return new StackData(new BedrockInventory.ItemStack(itemId, stackSize, metadata, blockRuntimeId, damage, data.metadata()),
                data.preview());
    }

    private static DecodedItemData readItemData(ByteBuf extra) {
        if (!extra.isReadable()) return new DecodedItemData(0, ItemMetadata.EMPTY);
        if (extra.readableBytes() < Short.BYTES) return new DecodedItemData(-1, ItemMetadata.EMPTY);
        int marker = extra.readShortLE();
        if (marker == 0) return new DecodedItemData(0, ItemMetadata.EMPTY);
        if (marker != -1 || !extra.isReadable() || extra.readUnsignedByte() != 1)
            return new DecodedItemData(-1, ItemMetadata.EMPTY);
        try (var stream = new ByteBufInputStream(extra)) {
            if (!(NbtIo.read(stream, NbtFormat.LITTLE_ENDIAN, extra.readableBytes()).root() instanceof CompoundTag tag)) {
                return new DecodedItemData(-1, ItemMetadata.EMPTY);
            }
            return new DecodedItemData(tag.contains("Damage") ? tag.getInt("Damage") : 0,
                    ItemMetadataCodec.fromBedrockTag(tag), preview(tag));
        } catch (IOException | IllegalArgumentException invalidTag) {
            return new DecodedItemData(-1, ItemMetadata.EMPTY);
        }
    }

    private static BedrockInventory.Preview preview(CompoundTag tag) {
        String name = tag.value().get("display") instanceof CompoundTag display
                && display.value().get("Name") instanceof StringTag text ? text.value() : "";
        if (tag.value().get("ench") instanceof ListTag list && !list.value().isEmpty()
                && list.value().getFirst() instanceof CompoundTag first
                && first.value().get("id") instanceof com.jaiden.steorra.api.nbt.ShortTag id
                && first.value().get("lvl") instanceof com.jaiden.steorra.api.nbt.ShortTag level)
            return new BedrockInventory.Preview(name, id.value(), level.value());
        return new BedrockInventory.Preview(name, -1, 0);
    }

    private record DecodedItemData(int damage, ItemMetadata metadata, BedrockInventory.Preview preview) {
        DecodedItemData(int damage, ItemMetadata metadata) { this(damage, metadata, null); }
    }

    static void writeStack(ByteBuf output, BedrockInventory.ItemStack item) {
        output.writeShortLE(item.itemId()).writeShortLE(item.count());
        BedrockBinary.writeUnsignedVarInt(output, item.metadata());
        output.writeBoolean(false);
        BedrockBinary.writeUnsignedVarInt(output, item.blockRuntimeId());
        writeStackData(output, item);
    }

    private static void writeStackData(ByteBuf output, BedrockInventory.ItemStack item) {
        if (item.itemId() == 0) {
            BedrockBinary.writeUnsignedVarInt(output, 0);
        } else if (item.damage() > 0 || !item.itemData().equals(ItemMetadata.EMPTY)) {
            byte[] tag = NbtIo.writeUnnamed(ItemMetadataCodec.toBedrockTag(item.itemData(), item.damage()),
                    NbtFormat.LITTLE_ENDIAN);
            if (tag.length > 64 * 1024) throw new IllegalArgumentException("Item NBT is too large");
            BedrockBinary.writeUnsignedVarInt(output, 3 + tag.length + 2 * Integer.BYTES);
            output.writeShortLE(-1).writeByte(1).writeBytes(tag).writeZero(2 * Integer.BYTES);
        } else {
            BedrockBinary.writeUnsignedVarInt(output, 10);
            output.writeZero(10);
        }
    }

    private static int count(ByteBuf input, int max) {
        int count = BedrockBinary.readUnsignedVarInt(input);
        if (count < 0 || count > max) throw new IllegalArgumentException("Invalid inventory field length: " + count);
        return count;
    }
}
