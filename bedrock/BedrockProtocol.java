package com.jaiden.steorra.core.network.bedrock;

public final class BedrockProtocol {
    private BedrockProtocol() {}

    public static final int PROTOCOL_VERSION = 2259;
    public static boolean supports(int protocol) { return protocol == PROTOCOL_VERSION; }
    public static final String MINECRAFT_VERSION = "1.26.70";
    public static final int RAKNET_FRAME_ID = 0xFE;
    public static final float PLAYER_POSITION_OFFSET = 1.62F;

    public static final int LOGIN_PACKET = 0x01;
    public static final int PLAY_STATUS_PACKET = 0x02;
    public static final int SERVER_TO_CLIENT_HANDSHAKE_PACKET = 0x03;
    public static final int CLIENT_TO_SERVER_HANDSHAKE_PACKET = 0x04;
    public static final int DISCONNECT_PACKET = 0x05;
    public static final int RESOURCE_PACKS_INFO_PACKET = 0x06;
    public static final int RESOURCE_PACK_STACK_PACKET = 0x07;
    public static final int RESOURCE_PACK_CLIENT_RESPONSE_PACKET = 0x08;
    public static final int TEXT_PACKET = 0x09;
    public static final int SET_TIME_PACKET = 0x0A;
    public static final int ADD_PLAYER_PACKET = 0x0C;
    public static final int REMOVE_ACTOR_PACKET = 0x0E;
    public static final int MOVE_PLAYER_PACKET = 0x13;
    public static final int UPDATE_BLOCK_PACKET = 0x15;
    public static final int LEVEL_EVENT_PACKET = 0x19;
    public static final int ACTOR_EVENT_PACKET = 0x1B;
    public static final int UPDATE_ATTRIBUTES_PACKET = 0x1D;
    public static final int SERVERBOUND_CURSOR_ITEM_DRAG_PACKET = 0x166;
    public static final int INVENTORY_TRANSACTION_PACKET = 0x1E;
    public static final int MOB_EQUIPMENT_PACKET = 0x1F;
    public static final int INTERACT_PACKET = 0x21;
    public static final int BLOCK_PICK_REQUEST_PACKET = 0x22;
    public static final int EMOTE_PACKET = 0x8A;
    public static final int EMOTE_LIST_PACKET = 0x98;
    public static final int REQUEST_ABILITY_PACKET = 0xB8;
    public static final int PLAYER_ACTION_PACKET = 0x24;
    public static final int SET_ACTOR_DATA_PACKET = 0x27;
    public static final int SET_ACTOR_MOTION_PACKET = 0x28;
    public static final int SET_ACTOR_LINK_PACKET = 0x29;
    public static final int SET_HEALTH_PACKET = 0x2A;
    public static final int SET_SPAWN_POSITION_PACKET = 0x2B;
    public static final int ANIMATE_PACKET = 0x2C;
    public static final int RESPAWN_PACKET = 0x2D;
    public static final int CONTAINER_OPEN_PACKET = 0x2E;
    public static final int CONTAINER_CLOSE_PACKET = 0x2F;
    public static final int PLAYER_HOTBAR_PACKET = 0x30;
    public static final int INVENTORY_CONTENT_PACKET = 0x31;
    public static final int INVENTORY_SLOT_PACKET = 0x32;
    public static final int CRAFTING_DATA_PACKET = 0x34;
    public static final int START_GAME_PACKET = 0x0B;
    public static final int LEVEL_CHUNK_PACKET = 0x3A;
    public static final int SET_COMMANDS_ENABLED_PACKET = 0x3B;
    public static final int SET_DIFFICULTY_PACKET = 0x3C;
    public static final int CHANGE_DIMENSION_PACKET = 0x3D;
    public static final int SET_PLAYER_GAME_TYPE_PACKET = 0x3E;
    public static final int PLAYER_SKIN_PACKET = 0x5D;
    public static final int LEVEL_SOUND_EVENT_PACKET = 0x7B;
    public static final int ITEM_STACK_REQUEST_PACKET = 0x93;
    public static final int ITEM_STACK_RESPONSE_PACKET = 0x94;
    public static final int PLAYER_LIST_PACKET = 0x3F;
    public static final int REQUEST_CHUNK_RADIUS_PACKET = 0x45;
    public static final int CHUNK_RADIUS_UPDATED_PACKET = 0x46;
    public static final int SET_LOCAL_PLAYER_AS_INITIALIZED_PACKET = 0x71;
    public static final int NETWORK_STACK_LATENCY_PACKET = 0x73;
    public static final int AVAILABLE_ENTITY_IDENTIFIERS_PACKET = 0x77;
    public static final int NETWORK_CHUNK_PUBLISHER_UPDATE_PACKET = 0x79;
    public static final int CORRECT_PLAYER_MOVE_PREDICTION_PACKET = 0xA1;
    public static final int ITEM_REGISTRY_PACKET = 0xA2;
    public static final int BIOME_DEFINITION_LIST_PACKET = 0x7A;
    public static final int CLIENT_CACHE_STATUS_PACKET = 0x81;
    public static final int NETWORK_SETTINGS_PACKET = 0x8F;
    public static final int PLAYER_AUTH_INPUT_PACKET = 0x90;
    public static final int ANVIL_DAMAGE_PACKET = 0x8D;
    public static final int CREATIVE_CONTENT_PACKET = 0x91;
    public static final int PLAYER_ENCHANT_OPTIONS_PACKET = 0x92;
    public static final int PACKET_VIOLATION_WARNING_PACKET = 0x9C;
    public static final int REMOVE_OBJECTIVE_PACKET = 0x6A;
    public static final int SET_DISPLAY_OBJECTIVE_PACKET = 0x6B;
    public static final int SET_SCORE_PACKET = 0x6C;
    public static final int UPDATE_ABILITIES_PACKET = 0xBB;
    public static final int REQUEST_NETWORK_SETTINGS_PACKET = 0xC1;
    public static final int SET_PLAYER_INVENTORY_OPTIONS_PACKET = 0x133;
    public static final int PLAYER_START_ITEM_COOLDOWN_PACKET = 0xB0;
    public static final int SET_PLAYER_FURNACE_OPTIONS_PACKET = 0x15F;
    public static final int PLAYER_TOGGLE_ARMOR_VISIBILITY_REQUEST_PACKET = 0x16C;
    public static final int SET_DEFAULT_GAME_TYPE_PACKET = 0x69;
    public static final int SETTINGS_COMMAND_PACKET = 0x8C;
    public static final int SERVERBOUND_LOADING_SCREEN_PACKET = 0x138;
    public static final int CLIENT_MOVEMENT_PREDICTION_SYNC_PACKET = 0x142;
    public static final int JIGSAW_STRUCTURE_DATA_PACKET = 0x139;
    public static final int VOXEL_SHAPES_PACKET = 0x151;

    public static final int PACKET_ID_MASK = 0x3FF;
    public static final int COMPRESSION_THRESHOLD = 128;

    public static final int COMPRESSION_ZLIB = 0;
    public static final int COMPRESSION_SNAPPY = 1;
    public static final int COMPRESSION_NONE = 2;

    public static final int COMPRESSION_HEADER_ZLIB = 0x00;
    public static final int COMPRESSION_HEADER_SNAPPY = 0x01;
    public static final int COMPRESSION_HEADER_NONE = 0xFF;
}
