package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockBinary;
import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

import java.util.ArrayList;
import java.util.List;

public final class StackPackets {
    private StackPackets() {}

    public record Slot(int container, int index, int netId) {
        static Slot read(ByteBuf in) {
            int container = in.readUnsignedByte();
            if (BedrockPacketCodec.readFlag(in)) {
                in.skipBytes(4);
                container = -1;
            }
            return new Slot(container, in.readUnsignedByte(), in.readIntLE());
        }
        void write(ByteBuf out) {
            out.writeByte(container).writeBoolean(false).writeByte(index).writeIntLE(netId);
        }
    }

    public record Action(int type, int amount, Slot from, Slot to, int recipeId) {
        public Action(int type, int amount, Slot from, Slot to) { this(type, amount, from, to, 0); }
    }
    public record Request(int id, List<Action> actions, String name) {
        public Request(int id, List<Action> actions) { this(id, actions, null); }
        public Request { actions = List.copyOf(actions); }
        void write(ByteBuf out) {
            BedrockBinary.writeVarInt(out, id);
            BedrockBinary.writeUnsignedVarInt(out, actions.size());
            for (var action : actions) {
                BedrockBinary.writeUnsignedVarInt(out, action.type());
                out.writeByte(tag(action.type()));
                switch (action.type()) {
                    case 0, 1, 2, 3, 4, 5 -> {
                        if (action.type() != 2) out.writeByte(action.amount());
                        action.from().write(out);
                        if (action.type() == 3) out.writeBoolean(false);
                        else if (action.type() < 3) action.to().write(out);
                    }
                    case 6 -> out.writeByte(action.amount());
                    case 10, 11, 12 -> {
                        BedrockBinary.writeUnsignedVarInt(out, action.recipeId());
                        out.writeByte(action.amount());
                        if (action.type() == 11) out.writeByte(0);
                    }
                    case 13 -> {
                        BedrockBinary.writeUnsignedVarInt(out, action.recipeId());
                        out.writeIntLE(name == null ? -1 : 0);
                    }
                    default -> throw new IllegalArgumentException("Unsupported stack action");
                }
            }
            out.writeByte(name == null ? 0 : 1);
            if (name != null) BedrockBinary.writeString(out, name);
            out.writeIntLE(-1);
        }
    }

    public record Requests(List<Request> entries) implements BedrockPacket {
        public Requests { entries = List.copyOf(entries); }
        @Override public int packetId() { return BedrockProtocol.ITEM_STACK_REQUEST_PACKET; }
    }

    public record Result(int id, boolean accepted) {}
    public record Responses(List<Result> entries) implements BedrockPacket {
        public Responses { entries = List.copyOf(entries); }
        @Override public int packetId() { return BedrockProtocol.ITEM_STACK_RESPONSE_PACKET; }
        ByteBuf write() {
            ByteBuf out = Unpooled.buffer();
            BedrockBinary.writeUnsignedVarInt(out, entries.size());
            for (var result : entries) {
                out.writeByte(result.accepted() ? 0 : 1);
                BedrockBinary.writeVarInt(out, result.id());
                out.writeBoolean(true).writeBoolean(false);
            }
            return out;
        }
    }

    private static int count(ByteBuf in, int max) {
        int n = BedrockBinary.readUnsignedVarInt(in);
        if (n < 0 || n > max) throw new IllegalArgumentException("Stack request limit");
        return n;
    }

    static Requests read(ByteBuf in) {
        int size = count(in, 16);
        var entries = new ArrayList<Request>(size);
        for (int i = 0; i < size; i++) entries.add(readOne(in));
        if (in.isReadable()) throw new IllegalArgumentException("Trailing stack request data");
        return new Requests(entries);
    }

    private static int tag(int type) { return type < 7 ? type : type + 2; }

    private static void ingredients(ByteBuf in, int id) {
        int size = count(in, 64);
        for (int i = 0; i < size; i++) {
            int kind = BedrockBinary.readUnsignedVarInt(in);
            in.readUnsignedByte();
            switch (kind) {
                case 0 -> { }
                case 1 -> {
                    BedrockBinary.readString(in, 256);
                    BedrockBinary.readVarInt(in);
                }
                case 2 -> {
                    BedrockBinary.readString(in, 1024);
                    in.skipBytes(2);
                }
                case 3 -> BedrockBinary.readString(in, 256);
                default -> throw new UnsupportedAction(id);
            }
            in.skipBytes(2);
        }
    }

    private static void results(ByteBuf in) {
        int size = count(in, 16);
        for (int i = 0; i < size; i++) {
            int kind = BedrockBinary.readUnsignedVarInt(in);
            in.readUnsignedByte();
            if (kind != 0) {
                BedrockBinary.readString(in, 256);
                BedrockBinary.readVarInt(in);
            }
            in.skipBytes(2);
            BedrockBinary.readUnsignedVarInt(in);
            in.skipBytes(count(in, 65536));
        }
    }

    static Request readOne(ByteBuf in) {
        int id = BedrockBinary.readVarInt(in);
        int n = count(in, 100);
        var actions = new ArrayList<Action>(n);
        boolean supported = true;
        int nameIndex = -1;
        for (int i = 0; i < n; i++) {
            int type = BedrockBinary.readUnsignedVarInt(in);
            if (in.readUnsignedByte() != tag(type)) supported = false;
            switch (type) {
                case 0, 1, 2 -> actions.add(new Action(type, type == 2 ? 0 : in.readUnsignedByte(),
                        Slot.read(in), Slot.read(in)));
                case 3, 4, 5 -> {
                    actions.add(new Action(type, in.readUnsignedByte(), Slot.read(in), null));
                    if (type == 3) BedrockPacketCodec.readFlag(in);
                }
                case 6 -> actions.add(new Action(type, in.readUnsignedByte(), null, null));
                case 7, 17 -> supported = false;
                case 8, 9 -> {
                    supported = false;
                    BedrockBinary.readVarInt(in);
                    BedrockBinary.readVarInt(in);
                    if (type == 9) in.skipBytes(4);
                }
                case 10, 11, 12, 13 -> {
                    int recipe = BedrockBinary.readUnsignedVarInt(in);
                    int amount = type == 13 ? 1 : in.readUnsignedByte();
                    if (type == 11) ingredients(in, id);
                    if (type == 13) {
                        nameIndex = in.readIntLE();
                        if (i != 0 || nameIndex < -1) supported = false;
                    }
                    actions.add(new Action(type, amount, null, null, recipe));
                }
                case 14 -> {
                    supported = false;
                    in.skipBytes(5);
                    BedrockBinary.readVarInt(in);
                }
                case 15, 16 -> {
                    supported = false;
                    BedrockBinary.readString(in, 256);
                    in.skipBytes(1);
                }
                case 18 -> {
                    results(in);
                    actions.add(new Action(type, in.readUnsignedByte(), null, null));
                }
                default -> throw new UnsupportedAction(id);
            }
        }
        int strings = count(in, 16);
        String name = null;
        for (int i = 0; i < strings; i++) {
            String value = BedrockBinary.readString(in, 1000);
            if (i == nameIndex) name = value;
        }
        in.readIntLE();
        if (strings != (nameIndex == -1 ? 0 : 1) || nameIndex >= strings) supported = false;
        return new Request(id, supported ? actions : List.of(), name);
    }

    public static final class UnsupportedAction extends RuntimeException {
        @java.io.Serial
        private static final long serialVersionUID = 1L;
        public final int id;
        UnsupportedAction(int id) {
            super(null, null, false, false);
            this.id = id;
        }
    }
}
