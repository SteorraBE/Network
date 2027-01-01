package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.api.nbt.*;
import com.jaiden.steorra.api.world.BlockPosition;
import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

import static com.jaiden.steorra.core.network.bedrock.BedrockBinary.*;
import static com.jaiden.steorra.core.network.bedrock.packet.BedrockPacketCodec.readFlag;

public sealed interface ClientRequests extends BedrockPacket {
    record DefaultMode(int mode) implements ClientRequests {
        public int packetId() { return BedrockProtocol.SET_DEFAULT_GAME_TYPE_PACKET; }
    }
    record SettingsCommand(String command, boolean silent) implements ClientRequests {
        public int packetId() { return BedrockProtocol.SETTINGS_COMMAND_PACKET; }
    }
    record PickActor(long id, int slot, boolean withData) implements ClientRequests {
        public int packetId() { return BedrockProtocol.ACTOR_PICK_REQUEST_PACKET; }
    }
    record OpenSign(BlockPosition pos, boolean front) implements ClientRequests {
        public int packetId() { return BedrockProtocol.OPEN_SIGN_PACKET; }
    }
    record BlockData(BlockPosition pos, CompoundTag tag) implements ClientRequests {
        public int packetId() { return BedrockProtocol.BLOCK_ACTOR_DATA_PACKET; }
    }
    record InventoryOpen(int window, int type, long entity) implements ClientRequests {
        public int packetId() { return BedrockProtocol.CONTAINER_OPEN_PACKET; }
    }
    record Npc(long id, int action) implements ClientRequests {
        public int packetId() { return BedrockProtocol.NPC_REQUEST_PACKET; }
    }
    record Filter(String text, boolean response) implements ClientRequests {
        public int packetId() { return BedrockProtocol.LEGACY_A3_PACKET; }
    }
    record Tracking(int action, int id) implements ClientRequests {
        public int packetId() { return BedrockProtocol.POSITION_TRACKING_DB_CLIENT_REQUEST_PACKET; }
    }
    record MissingTracking(int id) implements ClientRequests {
        public int packetId() { return BedrockProtocol.POSITION_TRACKING_DB_SERVER_BROADCAST_PACKET; }
    }
    record Structure(String name, int action) implements ClientRequests {
        public int packetId() { return BedrockProtocol.STRUCTURE_TEMPLATE_DATA_REQUEST_PACKET; }
    }
    record MissingStructure(String name, int action) implements ClientRequests {
        public int packetId() { return BedrockProtocol.STRUCTURE_TEMPLATE_DATA_RESPONSE_PACKET; }
    }
    record Music(int id, String sound) implements ClientRequests {
        public int packetId() { return BedrockProtocol.SERVERBOUND_REQUEST_ONLINE_MUSIC_PLAYBACK_PACKET; }
    }
    record MissingMusic(int id) implements ClientRequests {
        public int packetId() { return BedrockProtocol.CLIENTBOUND_ONLINE_MUSIC_PLAYBACK_RESPONSE_PACKET; }
    }
    record Options(Integer graphics, Boolean profanity) implements ClientRequests {
        public int packetId() { return BedrockProtocol.UPDATE_CLIENT_OPTIONS_PACKET; }
    }
    record Diagnostics(float fps, float clientTick) implements ClientRequests {
        public int packetId() { return BedrockProtocol.SERVERBOUND_DIAGNOSTICS_PACKET; }
    }
    record Chat(String text, boolean local) implements ClientRequests {
        public int packetId() { return BedrockProtocol.CHAT_PACKET; }
    }
    record Terrain(int dimension, int x, int y, int z, byte[] offsets) implements ClientRequests {
        public int packetId() { return BedrockProtocol.SUB_CHUNK_REQUEST_PACKET; }
    }
    record MissingTerrain(Terrain request, boolean wrongDimension) implements ClientRequests {
        public int packetId() { return BedrockProtocol.SUB_CHUNK_PACKET; }
    }

    enum Action { DISCONNECT, ABILITIES, COMMANDS, MODE, DIFFICULTY, INVENTORY, BLOCK, NOTICE, UNSUPPORTED }
    record Control(int packetId, Action action, BlockPosition pos, String feature) implements ClientRequests {
        Control(int id, Action action) { this(id, action, null, null); }
    }

    private static BlockPosition pos(ByteBuf in) {
        var p = readBlockPosition(in);
        return new BlockPosition(p.x(), p.y(), p.z());
    }

    private static int count(ByteBuf in, int max) {
        int n = readUnsignedVarInt(in);
        if (n < 0 || n > max) throw new IllegalArgumentException("Invalid client request count");
        return n;
    }

    private static CompoundTag compound(ByteBuf in) {
        if (in.readableBytes() > 65536) throw new IllegalArgumentException("Block data too large");
        byte[] bytes = new byte[in.readableBytes()];
        in.readBytes(bytes);
        if (NbtIo.read(bytes, NbtFormat.NETWORK).root() instanceof CompoundTag tag) return tag;
        throw new IllegalArgumentException("Expected block compound");
    }

    private static void structureSettings(ByteBuf in) {
        readString(in, 1024);
        readFlag(in); readFlag(in); readFlag(in);
        pos(in); pos(in); readVarLong(in);
        in.skipBytes(3 + 8 + 4 + 12);
    }

    private static Diagnostics diagnostics(ByteBuf in) {
        float fps = in.readFloatLE();
        in.skipBytes(4);
        float tick = in.readFloatLE();
        in.skipBytes(24);
        in.skipBytes(count(in, 512) * 9);
        for (int n = count(in, 2048); n > 0; n--) {
            readString(in, 1024); readString(in, 1024); in.skipBytes(9);
            if (readFlag(in)) in.skipBytes(12);
            if (readFlag(in)) readString(in, 1024);
        }
        for (int n = count(in, 2048); n > 0; n--) {
            readString(in, 1024); in.skipBytes(17);
        }
        if (readFlag(in)) for (int n = count(in, 2048); n > 0; n--) {
            readString(in, 1024); in.skipBytes(8);
        }
        for (int n = count(in, 2048); n > 0; n--) {
            readString(in, 1024); readString(in, 1024); in.skipBytes(24);
        }
        return new Diagnostics(fps, tick);
    }

    private static Chat chat(ByteBuf in) {
        String key = readString(in, 1024);
        String sender = readString(in, 1024);
        readString(in, 1024);
        String message = readString(in, 4096);
        String redacted = readString(in, 4096);
        readString(in, 1024);
        String signature = readString(in, 8192);
        boolean room = readFlag(in);
        if (room) readString(in, 1024);
        if (readFlag(in)) for (int i = 0; i < 4; i++) if (readFlag(in)) readString(in, 1024);
        return new Chat(redacted.isEmpty() ? message : redacted,
                !room && key.isEmpty() && sender.isEmpty() && signature.isEmpty());
    }

    static ClientRequests decode(int id, ByteBuf in) {
        ClientRequests request = switch (id) {
            case BedrockProtocol.SET_DEFAULT_GAME_TYPE_PACKET -> new DefaultMode(readVarInt(in));
            case BedrockProtocol.SETTINGS_COMMAND_PACKET -> new SettingsCommand(readString(in, 4096), readFlag(in));
            case BedrockProtocol.DISCONNECT_PACKET -> {
                readVarInt(in);
                if (readUnsignedVarInt(in) == 0) { readString(in, 65536); readString(in, 65536); }
                yield new Control(id, Action.DISCONNECT);
            }
            case BedrockProtocol.ACTOR_PICK_REQUEST_PACKET -> new PickActor(in.readLongLE(), in.readUnsignedByte(), readFlag(in));
            case BedrockProtocol.CONTAINER_OPEN_PACKET -> {
                int window = in.readUnsignedByte(), type = in.readUnsignedByte();
                pos(in);
                yield new InventoryOpen(window, type, readVarLong(in));
            }
            case BedrockProtocol.LEGACY_37_PACKET -> {
                for (int i = 0; i < 5; i++) readUnsignedVarInt(in);
                in.readLongLE();
                yield new Control(id, Action.ABILITIES);
            }
            case BedrockProtocol.BLOCK_ACTOR_DATA_PACKET -> new BlockData(pos(in), compound(in));
            case BedrockProtocol.SET_DIFFICULTY_PACKET -> { readUnsignedVarInt(in); yield new Control(id, Action.DIFFICULTY); }
            case BedrockProtocol.SIMPLE_EVENT_PACKET -> { in.readUnsignedShortLE(); yield new Control(id, Action.COMMANDS); }
            case BedrockProtocol.NPC_REQUEST_PACKET -> {
                long entity = readUnsignedVarLong(in);
                int action = in.readUnsignedByte();
                readString(in, 32768); in.readUnsignedByte(); readString(in, 1024);
                yield new Npc(entity, action);
            }
            case BedrockProtocol.STRUCTURE_TEMPLATE_DATA_REQUEST_PACKET -> {
                String name = readString(in, 1024);
                pos(in); structureSettings(in);
                yield new Structure(name, in.readUnsignedByte());
            }
            case BedrockProtocol.UPDATE_PLAYER_GAME_TYPE_PACKET -> {
                readVarInt(in); readVarLong(in); readUnsignedVarLong(in);
                yield new Control(id, Action.MODE);
            }
            case BedrockProtocol.POSITION_TRACKING_DB_CLIENT_REQUEST_PACKET -> new Tracking(in.readUnsignedByte(), readVarInt(in));
            case BedrockProtocol.LEGACY_A3_PACKET -> new Filter(readString(in, 4096), readFlag(in));
            case BedrockProtocol.SUB_CHUNK_REQUEST_PACKET -> {
                int dimension = readVarInt(in);
                byte[] offsets = new byte[count(in, 4096) * 3];
                in.readBytes(offsets);
                yield new Terrain(dimension, in.readIntLE(), in.readIntLE(), in.readIntLE(), offsets);
            }
            case BedrockProtocol.REQUEST_PERMISSIONS_PACKET -> {
                in.readLongLE(); readVarInt(in); in.readUnsignedShortLE();
                yield new Control(id, Action.ABILITIES);
            }
            case BedrockProtocol.OPEN_SIGN_PACKET -> new OpenSign(pos(in), readFlag(in));
            case BedrockProtocol.SERVERBOUND_DIAGNOSTICS_PACKET -> diagnostics(in);
            case BedrockProtocol.UPDATE_CLIENT_OPTIONS_PACKET -> new Options(readFlag(in) ? (int) in.readUnsignedByte() : null, readFlag(in) ? readFlag(in) : null);
            case BedrockProtocol.CHAT_PACKET -> chat(in);
            case BedrockProtocol.SERVERBOUND_REQUEST_ONLINE_MUSIC_PLAYBACK_PACKET -> new Music(in.readIntLE(), readString(in, 1024));
            default -> extensions(id, in);
        };
        if (request != null && in.isReadable()) throw new IllegalArgumentException("Trailing client request data");
        return request;
    }

    private static Control extensions(int id, ByteBuf in) {
        switch (id) {
            case BedrockProtocol.MOVE_ACTOR_ABSOLUTE_PACKET -> {
                readUnsignedVarLong(in); in.skipBytes(16);
            }
            case BedrockProtocol.MAP_INFO_REQUEST_PACKET -> {
                readVarLong(in);
                long pixels = in.readUnsignedIntLE();
                if (pixels > 65536) throw new IllegalArgumentException("Map request too large");
                in.skipBytes((int) pixels * 6);
                return unsupported(id, "Map rendering");
            }
            case BedrockProtocol.BOSS_EVENT_PACKET -> {
                readVarLong(in); in.readByte(); readString(in, 4096); readString(in, 4096); in.skipBytes(6);
            }
            case BedrockProtocol.SHOW_CREDITS_PACKET -> { readUnsignedVarLong(in); readVarInt(in); }
            case BedrockProtocol.COMMAND_BLOCK_UPDATE_PACKET -> {
                BlockPosition target = null;
                if (readFlag(in)) {
                    target = pos(in); readUnsignedVarInt(in); readFlag(in); readFlag(in);
                } else readUnsignedVarLong(in);
                for (int i = 0; i < 4; i++) readString(in, 65536);
                readFlag(in); in.skipBytes(4); readFlag(in); readFlag(in);
                return new Control(id, Action.BLOCK, target, "Command blocks");
            }
            case BedrockProtocol.STRUCTURE_BLOCK_UPDATE_PACKET -> {
                var target = pos(in);
                readString(in, 1024);
                if (readFlag(in)) readString(in, 1024);
                readString(in, 4096); readFlag(in); readFlag(in); readVarInt(in);
                structureSettings(in);
                in.readByte(); readFlag(in); readFlag(in); readFlag(in);
                return new Control(id, Action.BLOCK, target, "Structure blocks");
            }
            case BedrockProtocol.PURCHASE_RECEIPT_PACKET -> {
                for (int n = count(in, 128); n > 0; n--) readString(in, 65536);
                return unsupported(id, "Marketplace purchases");
            }
            case BedrockProtocol.SUB_CLIENT_LOGIN_PACKET -> { skipBytes(in); return unsupported(id, "Sub-clients"); }
            case BedrockProtocol.AUTOMATION_CLIENT_CONNECT_PACKET -> { readString(in, 4096); return unsupported(id, "Automation"); }
            case BedrockProtocol.BOOK_EDIT_PACKET -> {
                readVarInt(in);
                switch (count(in, 4)) {
                    case 0, 1 -> { readVarInt(in); readString(in, 8192); readString(in, 1024); }
                    case 2 -> readVarInt(in);
                    case 3 -> { readVarInt(in); readVarInt(in); }
                    case 4 -> { readString(in, 1024); readString(in, 1024); readString(in, 128); }
                }
                return new Control(id, Action.INVENTORY, null, "Book editing");
            }
            case BedrockProtocol.LAB_TABLE_PACKET -> {
                in.readByte(); var target = pos(in); in.readByte();
                return new Control(id, Action.BLOCK, target, "Lab tables");
            }
            case BedrockProtocol.LEGACY_75_PACKET, BedrockProtocol.SCRIPT_MESSAGE_PACKET -> { readString(in, 1024); skipBytes(in); }
            case BedrockProtocol.LECTERN_UPDATE_PACKET -> {
                in.skipBytes(2);
                return new Control(id, Action.BLOCK, pos(in), "Lecterns");
            }
            case BedrockProtocol.MAP_CREATE_LOCKED_COPY_PACKET -> { readVarLong(in); readVarLong(in); return unsupported(id, "Map locking"); }
            case BedrockProtocol.STRUCTURE_TEMPLATE_DATA_RESPONSE_PACKET -> {
                readString(in, 1024);
                if (readFlag(in)) compound(in.readSlice(in.readableBytes() - 1));
                in.readByte();
            }
            case BedrockProtocol.CLIENT_CACHE_BLOB_STATUS_PACKET -> {
                in.skipBytes(8 * count(in, 4096)); in.skipBytes(8 * count(in, 4096));
            }
            case BedrockProtocol.MULTIPLAYER_SETTINGS_PACKET -> { readVarInt(in); return unsupported(id, "Client multiplayer settings"); }
            case BedrockProtocol.DEBUG_INFO_PACKET -> { readVarLong(in); skipBytes(in); }
            case BedrockProtocol.CREATE_PHOTO_PACKET -> {
                in.readLongLE(); readString(in, 1024); readString(in, 1024);
                return unsupported(id, "Photos");
            }
            case BedrockProtocol.LEGACY_AD_PACKET -> { readVarLong(in); return unsupported(id, "Photos"); }
            case BedrockProtocol.CODE_BUILDER_SOURCE_PACKET -> { in.skipBytes(3); return unsupported(id, "Code Builder"); }
            case BedrockProtocol.EDITOR_NETWORK_PACKET -> {
                readFlag(in); readString(in, 1024); readString(in, 65536);
                return unsupported(id, "Editor sessions");
            }
            case BedrockProtocol.GAME_TEST_RESULTS_PACKET -> { readFlag(in); readString(in, 65536); readString(in, 1024); }
            case BedrockProtocol.PLAYER_TOGGLE_CRAFTER_SLOT_REQUEST_PACKET -> {
                var target = new BlockPosition(in.readIntLE(), in.readIntLE(), in.readIntLE());
                in.readByte(); readFlag(in);
                return new Control(id, Action.BLOCK, target, "Crafter slots");
            }
            case BedrockProtocol.CLIENT_CAMERA_AIM_ASSIST_PACKET -> { readString(in, 1024); in.readByte(); readFlag(in); }
            case BedrockProtocol.SERVERBOUND_PACK_SETTING_CHANGE_PACKET -> {
                readUuid(in); readString(in, 1024);
                switch (count(in, 3)) {
                    case 0 -> in.readFloatLE();
                    case 1 -> readFlag(in);
                    case 2 -> readString(in, 4096);
                    case 3 -> { for (int n = count(in, 256); n > 0; n--) readString(in, 4096); }
                }
            }
            case BedrockProtocol.SERVERBOUND_DATA_STORE_PACKET -> {
                readString(in, 1024);
                switch (count(in, 2)) {
                    case 0 -> in.readDoubleLE();
                    case 1 -> readFlag(in);
                    case 2 -> readString(in, 65536);
                }
                in.readIntLE();
            }
            case BedrockProtocol.RESOURCE_PACKS_READY_FOR_VALIDATION_PACKET, BedrockProtocol.SERVERBOUND_MATCHMAKING_CANCEL_PACKET -> { }
            case BedrockProtocol.PARTY_CHANGED_PACKET -> { if (readFlag(in)) { readString(in, 1024); readFlag(in); } }
            case BedrockProtocol.SERVERBOUND_DATA_DRIVEN_SCREEN_CLOSED_PACKET -> { in.readIntLE(); readString(in, 4096); }
            case BedrockProtocol.PARTY_DESTINATION_COOKIE_RESPONSE_PACKET -> { readString(in, 4096); readFlag(in); }
            case BedrockProtocol.SERVERBOUND_STONECUTTER_SET_RECIPE_PACKET -> {
                in.readByte(); readVarInt(in);
                return new Control(id, Action.INVENTORY, null, "Stonecutters");
            }
            case BedrockProtocol.SERVERBOUND_REGISTER_AUDIO_CONTENT_PACKET -> {
                for (int n = count(in, 1024); n > 0; n--)
                    for (int i = 0; i < 4; i++) readString(in, 65536);
            }
            case BedrockProtocol.VIRTUAL_CONTAINER_CLOSE_PACKET -> { readUnsignedVarLong(in); in.skipBytes(2); }
            default -> { return null; }
        }
        return new Control(id, Action.NOTICE);
    }

    private static Control unsupported(int id, String feature) {
        return new Control(id, Action.UNSUPPORTED, null, feature);
    }

    private static void skipBytes(ByteBuf in) { in.skipBytes(count(in, 2 * 1024 * 1024)); }

    static ByteBuf encode(ClientRequests packet) {
        var out = Unpooled.buffer();
        try {
            switch (packet) {
                case DefaultMode mode -> writeVarInt(out, mode.mode());
                case SettingsCommand cmd -> { writeString(out, cmd.command()); out.writeBoolean(cmd.silent()); }
                case Filter filter -> { writeString(out, filter.text()); out.writeBoolean(filter.response()); }
                case MissingTracking missing -> {
                    out.writeByte(2);
                    writeVarInt(out, missing.id());
                    out.writeBytes(NbtIo.writeUnnamed(CompoundTag.empty(), NbtFormat.NETWORK));
                }
                case MissingMusic missing -> {
                    out.writeIntLE(missing.id());
                    writeString(out, "notfound"); writeString(out, ""); writeString(out, "");
                }
                case MissingStructure missing -> {
                    writeString(out, missing.name());
                    out.writeBoolean(false).writeByte(missing.action() == 3 ? 2 : 1);
                }
                case MissingTerrain missing -> {
                    var req = missing.request();
                    out.writeBoolean(false);
                    writeVarInt(out, req.dimension());
                    out.writeIntLE(req.x()).writeIntLE(req.y()).writeIntLE(req.z());
                    writeUnsignedVarInt(out, req.offsets().length / 3);
                    for (int i = 0; i < req.offsets().length; i += 3) {
                        out.writeBytes(req.offsets(), i, 3).writeByte(missing.wrongDimension() ? 3 : 2).writeZero(6);
                    }
                }
                default -> throw new IllegalArgumentException("Inbound-only client request");
            }
            return out;
        } catch (RuntimeException e) {
            out.release();
            throw e;
        }
    }
}
