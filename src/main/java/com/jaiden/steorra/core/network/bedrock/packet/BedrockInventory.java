package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockBinary.BlockPosition;
import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import com.jaiden.steorra.core.network.bedrock.BedrockBinary;
import com.jaiden.steorra.api.nbt.CompoundTag;

import java.util.List;

public final class BedrockInventory {
    public static final int PLAYER_INVENTORY = 0;
    public static final int PLAYER_INVENTORY_SIZE = 36;
    public static final int COMBINED_HOTBAR_AND_INVENTORY = 12;
    public static final int ARMOR_CONTAINER = 6;
    public static final int LEVEL_ENTITY_CONTAINER = 7;
    public static final int OFFHAND_CONTAINER = 34;
    public static final int CRAFTING_INPUT_CONTAINER = 13;
    public static final int CURSOR_CONTAINER = 59;
    public static final int OFFHAND_WINDOW = 119;
    public static final int ARMOR_WINDOW = 120;
    public static final int UI_WINDOW = 124;
    public static final int CURSOR_SLOT = 0;
    public static final int HAND_GRID = 28;
    public static final int TABLE_GRID = 32;
    public static final int CRAFT_OUTPUT = 50;
    public static final int INVENTORY_WINDOW_TYPE = 0xFF;

    private BedrockInventory() {}

    public record ItemStack(int itemId, int count, int metadata, int blockRuntimeId, int damage,
                            CompoundTag itemData) {
        public static final ItemStack EMPTY = new ItemStack(0, 0, 0, 0);
        public ItemStack(int itemId, int count, int metadata, int blockRuntimeId) {
            this(itemId, count, metadata, blockRuntimeId, 0, CompoundTag.empty());
        }
        public ItemStack(int itemId, int count, int metadata, int blockRuntimeId, int damage) {
            this(itemId, count, metadata, blockRuntimeId, damage, damage > 0
                    ? CompoundTag.builder().putInt("Damage", damage).build() : CompoundTag.empty());
        }
        public ItemStack { if (itemData == null) throw new IllegalArgumentException("Item data cannot be null"); }
    }

    public record EnchantEntry(int id, int level) {}
    public record EnchantOption(int requiredLevel, List<EnchantEntry> enchants, String name, int networkId) {
        public EnchantOption { enchants = List.copyOf(enchants); }
    }
    public record EnchantOptions(List<EnchantOption> options) implements BedrockPacket {
        public EnchantOptions { options = List.copyOf(options); }
        @Override public int packetId() { return BedrockProtocol.PLAYER_ENCHANT_OPTIONS_PACKET; }
    }

    public record AnvilDamage(BedrockBinary.BlockPosition position) implements BedrockPacket {
        @Override public int packetId() { return BedrockProtocol.ANVIL_DAMAGE_PACKET; }
    }

    public record ItemDefinition(String identifier, int runtimeId, boolean componentBased,
                                 int version, CompoundTag components) {}

    public record ItemRegistry(List<ItemDefinition> entries) implements BedrockPacket {
        public ItemRegistry { entries = List.copyOf(entries); }
        @Override public int packetId() { return BedrockProtocol.ITEM_REGISTRY_PACKET; }
    }

    public record CreativeGroup(int tab, String label, ItemStack icon) {}
    public record CreativeEntry(ItemStack item, int group) {}

    public record CreativeContent(List<CreativeGroup> groups, List<CreativeEntry> items) implements BedrockPacket {
        public CreativeContent {
            groups = List.copyOf(groups);
            items = List.copyOf(items);
        }
        @Override public int packetId() { return BedrockProtocol.CREATIVE_CONTENT_PACKET; }
    }

    public record CraftingData(List<Recipe> recipes, int firstNetworkId) implements BedrockPacket {
        public CraftingData(List<Recipe> recipes) { this(recipes, 1); }

        public CraftingData {
            recipes = List.copyOf(recipes);
            if (firstNetworkId < 1) throw new IllegalArgumentException("Invalid recipe network ID");
        }
        @Override public int packetId() { return BedrockProtocol.CRAFTING_DATA_PACKET; }
    }

    public record Recipe(String id, int width, int height, List<String> ingredients, ItemStack result) {
        public Recipe { ingredients = List.copyOf(ingredients); }
    }

    public record FurnaceProperty(int window, int key, int value) implements BedrockPacket {
        @Override public int packetId() { return BedrockProtocol.CONTAINER_SET_DATA_PACKET; }
    }

    public record ArmorEquipment(long actorId, List<ItemStack> items) implements BedrockPacket {
        public ArmorEquipment {
            items = List.copyOf(items);
            if (items.size() != 4) throw new IllegalArgumentException("Armor requires four slots");
        }
        @Override public int packetId() { return BedrockProtocol.MOB_ARMOR_EQUIPMENT_PACKET; }
    }

    public record UiItem(int slot, ItemStack item) implements BedrockPacket {
        @Override public int packetId() { return BedrockProtocol.INVENTORY_SLOT_PACKET; }
    }

    public record FurnaceOptions(int type, int tab, boolean filtering, int layout) implements BedrockPacket {
        public static final int FURNACE = 1;

        public FurnaceOptions {
            if (type < 0 || type > 3 || tab < 0 || tab > 5 || layout < 0 || layout > 2)
                throw new IllegalArgumentException("Invalid furnace options");
        }

        @Override public int packetId() { return BedrockProtocol.SET_PLAYER_FURNACE_OPTIONS_PACKET; }
    }

    public record ArmorVisibility(boolean hidden) implements BedrockPacket {
        @Override public int packetId() { return BedrockProtocol.PLAYER_TOGGLE_ARMOR_VISIBILITY_REQUEST_PACKET; }
    }

    public record ItemCooldown(String category, int ticks) implements BedrockPacket {
        public ItemCooldown {
            if (category == null || category.isBlank() || ticks < 0)
                throw new IllegalArgumentException("Invalid item cooldown");
        }

        @Override public int packetId() { return BedrockProtocol.PLAYER_START_ITEM_COOLDOWN_PACKET; }
    }

    public record ScreenOptions(int leftTab, int rightTab, boolean filtering, int inventoryLayout,
                                int craftingLayout) implements BedrockPacket {
        public ScreenOptions() { this(5, 2, true, 2, 0); }

        public ScreenOptions {
            if (leftTab < 0 || leftTab > 6 || rightTab < 0 || rightTab > 3 || inventoryLayout < 0
                    || inventoryLayout > 3 || craftingLayout < 0 || craftingLayout > 3)
                throw new IllegalArgumentException("Invalid inventory options");
        }

        @Override public int packetId() { return BedrockProtocol.SET_PLAYER_INVENTORY_OPTIONS_PACKET; }
    }

    public record Abilities(long entityUniqueId, int gameMode, boolean operator, boolean flying) implements BedrockPacket {
        public Abilities(long entityUniqueId, int gameMode, boolean operator) {
            this(entityUniqueId, gameMode, operator, false);
        }
        @Override public int packetId() { return BedrockProtocol.UPDATE_ABILITIES_PACKET; }
    }

    public record CursorItem(ItemStack item) implements BedrockPacket {
        @Override public int packetId() { return BedrockProtocol.INVENTORY_SLOT_PACKET; }
    }

    public record HotbarItem(int slot, ItemStack item) implements BedrockPacket {
        @Override public int packetId() { return BedrockProtocol.INVENTORY_SLOT_PACKET; }
    }

    public record OpenPlayerInventory(BlockPosition position, int id, int type, long entityId) implements BedrockPacket {
        public OpenPlayerInventory(BlockPosition position, int id, int type) {
            this(position, id, type, -1);
        }

        public OpenPlayerInventory(BlockPosition position) { this(position, PLAYER_INVENTORY, INVENTORY_WINDOW_TYPE); }
        @Override public int packetId() { return BedrockProtocol.CONTAINER_OPEN_PACKET; }
    }

    public record ChestData(BlockPosition position, BlockPosition partner, boolean lead, boolean ender) implements BedrockPacket {
        public ChestData(BlockPosition position) { this(position, null, false, false); }
        @Override public int packetId() { return BedrockProtocol.BLOCK_ACTOR_DATA_PACKET; }
    }

    public record SignData(BlockPosition position, String text) implements BedrockPacket {
        @Override public int packetId() { return BedrockProtocol.BLOCK_ACTOR_DATA_PACKET; }
    }

    public record HopperData(BlockPosition position) implements BedrockPacket {
        @Override public int packetId() { return BedrockProtocol.BLOCK_ACTOR_DATA_PACKET; }
    }

    public record FurnaceData(BlockPosition position) implements BedrockPacket {
        @Override public int packetId() { return BedrockProtocol.BLOCK_ACTOR_DATA_PACKET; }
    }

    public record AddItem(long id, ItemStack item, float x, float y, float z,
                          float velocityX, float velocityY, float velocityZ) implements BedrockPacket {
        public AddItem(long id, ItemStack item, float x, float y, float z) {
            this(id, item, x, y, z, 0, 0, 0);
        }

        @Override public int packetId() { return BedrockProtocol.ADD_ITEM_ACTOR_PACKET; }
    }

    public record TakeItem(long itemId, long playerId) implements BedrockPacket {
        @Override public int packetId() { return BedrockProtocol.TAKE_ITEM_ACTOR_PACKET; }
    }

    public record CloseContainer(int id, int type, boolean initiatedByServer) implements BedrockPacket {
        @Override public int packetId() { return BedrockProtocol.CONTAINER_CLOSE_PACKET; }
    }

    public record Content(int id, int name, List<ItemStack> items) implements BedrockPacket {
        public Content {
            items = List.copyOf(items);
        }
        public Content(List<ItemStack> items) { this(PLAYER_INVENTORY, COMBINED_HOTBAR_AND_INVENTORY, items); }
        @Override public int packetId() { return BedrockProtocol.INVENTORY_CONTENT_PACKET; }
    }

    public record Equipment(long actorId, ItemStack item, int inventorySlot, int hotbarSlot, int container)
            implements BedrockPacket {
        @Override public int packetId() { return BedrockProtocol.MOB_EQUIPMENT_PACKET; }
    }

    public record CursorDrag(boolean started) implements BedrockPacket {
        @Override public int packetId() { return BedrockProtocol.SERVERBOUND_CURSOR_ITEM_DRAG_PACKET; }
    }

    public record Selection(int slot, int container, boolean select) implements BedrockPacket {
        @Override public int packetId() { return BedrockProtocol.PLAYER_HOTBAR_PACKET; }
    }

    public record Transaction(ItemUse itemUse, boolean resync, List<Action> actions, ItemRelease itemRelease)
            implements BedrockPacket {
        public Transaction { actions = List.copyOf(actions); }
        public Transaction(ItemUse itemUse, boolean resync) { this(itemUse, resync, List.of()); }
        public Transaction(ItemUse use, boolean resync, List<Action> actions) { this(use, resync, actions, null); }
        @Override public int packetId() { return BedrockProtocol.INVENTORY_TRANSACTION_PACKET; }
    }

    public record ItemRelease(int slot, int hand) {}

    public record Attack(long targetRuntimeId, int slot, int hand) implements BedrockPacket {
        @Override public int packetId() { return BedrockProtocol.INVENTORY_TRANSACTION_PACKET; }
    }

    public record ActorUse(long targetRuntimeId, int slot, int hand, int itemId, int action) implements BedrockPacket {
        public ActorUse(long targetRuntimeId, int slot, int hand, int itemId) {
            this(targetRuntimeId, slot, hand, itemId, 0);
        }

        @Override public int packetId() { return BedrockProtocol.INVENTORY_TRANSACTION_PACKET; }
    }

    public record FinishedEating(int itemId) implements BedrockPacket {
        @Override public int packetId() { return BedrockProtocol.COMPLETED_USING_ITEM_PACKET; }
    }

    public record Preview(String name, int enchantment, int level) {}

    public record Action(int source, Integer container, int slot, ItemStack before, ItemStack after, Preview preview) {
        public Action(int source, Integer container, int slot, ItemStack before, ItemStack after) {
            this(source, container, slot, before, after, null);
        }
        public static final int CONTAINER = 0;
        public static final int WORLD = 2;
        public static final int CREATIVE = 3;
        public static final int CRAFTING = 99999;
    }

    public record ItemUse(int action, BlockPosition clickedBlock, int face, int slot, int hand, ItemStack item,
                          float hitY) {
        public static final int PLACE = 0;
        public static final int USE_IN_AIR = 1;
        public static final int MAIN_HAND = 0;

        public ItemUse(int action, BlockPosition clickedBlock, int face, int slot, int hand, ItemStack item) {
            this(action, clickedBlock, face, slot, hand, item, 0);
        }
    }
}
