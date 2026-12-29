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
        public int packetId() { return 0x23; }
    }
    record OpenSign(BlockPosition pos, boolean front) implements ClientRequests {
        public int packetId() { return 0x12f; }
    }
    record BlockData(BlockPosition pos, CompoundTag tag) implements ClientRequests {
        public int packetId() { return 0x38; }
    }
    record InventoryOpen(int window, int type, long entity) implements ClientRequests {
        public int packetId() { return 0x2e; }
    }
    record Npc(long id, int action) implements ClientRequests {
        public int packetId() { return 0x62; }
    }
    record Filter(String text, boolean response) implements ClientRequests {
        public int packetId() { return 0xa3; }
    }
    record Tracking(int action, int id) implements ClientRequests {
        public int packetId() { return 0x9a; }
    }
    record MissingTracking(int id) implements ClientRequests {
        public int packetId() { return 0x99; }
    }
    record Structure(String name, int action) implements ClientRequests {
        public int packetId() { return 0x84; }
    }
    record MissingStructure(String name, int action) implements ClientRequests {
        public int packetId() { return 0x85; }
    }
    record Music(int id, String sound) implements ClientRequests {
        public int packetId() { return 0x16a; }
    }
    record MissingMusic(int id) implements ClientRequests {
        public int packetId() { return 0x16b; }
    }
    record Options(Integer graphics, Boolean profanity) implements ClientRequests {
        public int packetId() { return 0x143; }
    }
    record Diagnostics(float fps, float clientTick) implements ClientRequests {
        public int packetId() { return 0x13b; }
    }
    record Chat(String text, boolean local) implements ClientRequests {
        public int packetId() { return 0x169; }
    }
    record Terrain(int dimension, int x, int y, int z, byte[] offsets) implements ClientRequests {
        public int packetId() { return 0xaf; }
    }
    record MissingTerrain(Terrain request, boolean wrongDimension) implements ClientRequests {
        public int packetId() { return 0xae; }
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
            case 0x05 -> {
                readVarInt(in);
                if (readUnsignedVarInt(in) == 0) { readString(in, 65536); readString(in, 65536); }
                yield new Control(id, Action.DISCONNECT);
            }
            case 0x23 -> new PickActor(in.readLongLE(), in.readUnsignedByte(), readFlag(in));
            case 0x2e -> {
                int window = in.readUnsignedByte(), type = in.readUnsignedByte();
                pos(in);
                yield new InventoryOpen(window, type, readVarLong(in));
            }
            case 0x37 -> {
                for (int i = 0; i < 5; i++) readUnsignedVarInt(in);
                in.readLongLE();
                yield new Control(id, Action.ABILITIES);
            }
            case 0x38 -> new BlockData(pos(in), compound(in));
            case 0x3c -> { readUnsignedVarInt(in); yield new Control(id, Action.DIFFICULTY); }
            case 0x40 -> { in.readUnsignedShortLE(); yield new Control(id, Action.COMMANDS); }
            case 0x62 -> {
                long entity = readUnsignedVarLong(in);
                int action = in.readUnsignedByte();
                readString(in, 32768); in.readUnsignedByte(); readString(in, 1024);
                yield new Npc(entity, action);
            }
            case 0x84 -> {
                String name = readString(in, 1024);
                pos(in); structureSettings(in);
                yield new Structure(name, in.readUnsignedByte());
            }
            case 0x97 -> {
                readVarInt(in); readVarLong(in); readUnsignedVarLong(in);
                yield new Control(id, Action.MODE);
            }
            case 0x9a -> new Tracking(in.readUnsignedByte(), readVarInt(in));
            case 0xa3 -> new Filter(readString(in, 4096), readFlag(in));
            case 0xaf -> {
                int dimension = readVarInt(in);
                byte[] offsets = new byte[count(in, 4096) * 3];
                in.readBytes(offsets);
                yield new Terrain(dimension, in.readIntLE(), in.readIntLE(), in.readIntLE(), offsets);
            }
            case 0xb9 -> {
                in.readLongLE(); readVarInt(in); in.readUnsignedShortLE();
                yield new Control(id, Action.ABILITIES);
            }
            case 0x12f -> new OpenSign(pos(in), readFlag(in));
            case 0x13b -> diagnostics(in);
            case 0x143 -> new Options(readFlag(in) ? (int) in.readUnsignedByte() : null, readFlag(in) ? readFlag(in) : null);
            case 0x169 -> chat(in);
            case 0x16a -> new Music(in.readIntLE(), readString(in, 1024));
            default -> extensions(id, in);
        };
        if (request != null && in.isReadable()) throw new IllegalArgumentException("Trailing client request data");
        return request;
    }

    private static Control extensions(int id, ByteBuf in) {
        switch (id) {
            case 0x12 -> {
                readUnsignedVarLong(in); in.skipBytes(16);
            }
            case 0x44 -> {
                readVarLong(in);
                long pixels = in.readUnsignedIntLE();
                if (pixels > 65536) throw new IllegalArgumentException("Map request too large");
                in.skipBytes((int) pixels * 6);
                return unsupported(id, "Map rendering");
            }
            case 0x4a -> {
                readVarLong(in); in.readByte(); readString(in, 4096); readString(in, 4096); in.skipBytes(6);
            }
            case 0x4b -> { readUnsignedVarLong(in); readVarInt(in); }
            case 0x4e -> {
                BlockPosition target = null;
                if (readFlag(in)) {
                    target = pos(in); readUnsignedVarInt(in); readFlag(in); readFlag(in);
                } else readUnsignedVarLong(in);
                for (int i = 0; i < 4; i++) readString(in, 65536);
                readFlag(in); in.skipBytes(4); readFlag(in); readFlag(in);
                return new Control(id, Action.BLOCK, target, "Command blocks");
            }
            case 0x5a -> {
                var target = pos(in);
                readString(in, 1024);
                if (readFlag(in)) readString(in, 1024);
                readString(in, 4096); readFlag(in); readFlag(in); readVarInt(in);
                structureSettings(in);
                in.readByte(); readFlag(in); readFlag(in); readFlag(in);
                return new Control(id, Action.BLOCK, target, "Structure blocks");
            }
            case 0x5c -> {
                for (int n = count(in, 128); n > 0; n--) readString(in, 65536);
                return unsupported(id, "Marketplace purchases");
            }
            case 0x5e -> { skipBytes(in); return unsupported(id, "Sub-clients"); }
            case 0x5f -> { readString(in, 4096); return unsupported(id, "Automation"); }
            case 0x61 -> {
                readVarInt(in);
                switch (count(in, 4)) {
                    case 0, 1 -> { readVarInt(in); readString(in, 8192); readString(in, 1024); }
                    case 2 -> readVarInt(in);
                    case 3 -> { readVarInt(in); readVarInt(in); }
                    case 4 -> { readString(in, 1024); readString(in, 1024); readString(in, 128); }
                }
                return new Control(id, Action.INVENTORY, null, "Book editing");
            }
            case 0x6d -> {
                in.readByte(); var target = pos(in); in.readByte();
                return new Control(id, Action.BLOCK, target, "Lab tables");
            }
            case 0x75, 0xb1 -> { readString(in, 1024); skipBytes(in); }
            case 0x7d -> {
                in.skipBytes(2);
                return new Control(id, Action.BLOCK, pos(in), "Lecterns");
            }
            case 0x83 -> { readVarLong(in); readVarLong(in); return unsupported(id, "Map locking"); }
            case 0x85 -> {
                readString(in, 1024);
                if (readFlag(in)) compound(in.readSlice(in.readableBytes() - 1));
                in.readByte();
            }
            case 0x87 -> {
                in.skipBytes(8 * count(in, 4096)); in.skipBytes(8 * count(in, 4096));
            }
            case 0x8b -> { readVarInt(in); return unsupported(id, "Client multiplayer settings"); }
            case 0x9b -> { readVarLong(in); skipBytes(in); }
            case 0xab -> {
                in.readLongLE(); readString(in, 1024); readString(in, 1024);
                return unsupported(id, "Photos");
            }
            case 0xad -> { readVarLong(in); return unsupported(id, "Photos"); }
            case 0xb2 -> { in.skipBytes(3); return unsupported(id, "Code Builder"); }
            case 0xbe -> {
                readFlag(in); readString(in, 1024); readString(in, 65536);
                return unsupported(id, "Editor sessions");
            }
            case 0xc3 -> { readFlag(in); readString(in, 65536); readString(in, 1024); }
            case 0x132 -> {
                var target = new BlockPosition(in.readIntLE(), in.readIntLE(), in.readIntLE());
                in.readByte(); readFlag(in);
                return new Control(id, Action.BLOCK, target, "Crafter slots");
            }
            case 0x141 -> { readString(in, 1024); in.readByte(); readFlag(in); }
            case 0x149 -> {
                readUuid(in); readString(in, 1024);
                switch (count(in, 3)) {
                    case 0 -> in.readFloatLE();
                    case 1 -> readFlag(in);
                    case 2 -> readString(in, 4096);
                    case 3 -> { for (int n = count(in, 256); n > 0; n--) readString(in, 4096); }
                }
            }
            case 0x14c -> {
                readString(in, 1024);
                switch (count(in, 2)) {
                    case 0 -> in.readDoubleLE();
                    case 1 -> readFlag(in);
                    case 2 -> readString(in, 65536);
                }
                in.readIntLE();
            }
            case 0x154, 0x164 -> { }
            case 0x156 -> { if (readFlag(in)) { readString(in, 1024); readFlag(in); } }
            case 0x157 -> { in.readIntLE(); readString(in, 4096); }
            case 0x15e -> { readString(in, 4096); readFlag(in); }
            case 0x162 -> {
                in.readByte(); readVarInt(in);
                return new Control(id, Action.INVENTORY, null, "Stonecutters");
            }
            case 0x168 -> {
                for (int n = count(in, 1024); n > 0; n--)
                    for (int i = 0; i < 4; i++) readString(in, 65536);
            }
            case 0x16f -> { readUnsignedVarLong(in); in.skipBytes(2); }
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
