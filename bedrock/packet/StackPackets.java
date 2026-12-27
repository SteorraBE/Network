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

    public record Action(int type, int amount, Slot from, Slot to) {}
    public record Request(int id, List<Action> actions) {
        public Request { actions = List.copyOf(actions); }
        void write(ByteBuf out) {
            BedrockBinary.writeVarInt(out, id);
            BedrockBinary.writeUnsignedVarInt(out, actions.size());
            for (var action : actions) {
                BedrockBinary.writeUnsignedVarInt(out, action.type());
                out.writeByte(action.type());
                if (action.type() != 2) out.writeByte(action.amount());
                action.from().write(out);
                if (action.type() == 3) out.writeBoolean(false);
                else action.to().write(out);
            }
            out.writeByte(0).writeIntLE(-1);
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

    static Request readOne(ByteBuf in) {
        int id = BedrockBinary.readVarInt(in);
        int n = count(in, 32);
        var actions = new ArrayList<Action>(n);
        boolean supported = true;
        for (int i = 0; i < n; i++) {
            int type = BedrockBinary.readUnsignedVarInt(in);
            int tag = in.readUnsignedByte();
            if (type > 3 || tag != type) supported = false;
            switch (type) {
                case 0, 1, 2 -> actions.add(new Action(type, type == 2 ? 0 : in.readUnsignedByte(),
                        Slot.read(in), Slot.read(in)));
                case 3 -> {
                    actions.add(new Action(type, in.readUnsignedByte(), Slot.read(in), null));
                    BedrockPacketCodec.readFlag(in);
                }
                case 4, 5 -> {
                    in.readUnsignedByte();
                    Slot.read(in);
                }
                case 6 -> in.readUnsignedByte();
                case 7, 16 -> { }
                case 8, 9 -> {
                    BedrockBinary.readVarInt(in);
                    BedrockBinary.readVarInt(in);
                    if (type == 9) in.skipBytes(4);
                }
                case 10, 12, 13 -> {
                    BedrockBinary.readUnsignedVarInt(in);
                    in.skipBytes(type == 13 ? 4 : 1);
                }
                case 14 -> {
                    in.skipBytes(5);
                    BedrockBinary.readVarInt(in);
                }
                case 15 -> {
                    BedrockBinary.readString(in, 256);
                    in.skipBytes(1);
                }
                default -> throw new UnsupportedAction(id);
            }
        }
        int strings = count(in, 16);
        for (int i = 0; i < strings; i++) BedrockBinary.readString(in, 1000);
        in.readIntLE();
        return new Request(id, supported && strings == 0 ? actions : List.of());
    }

    public static final class UnsupportedAction extends RuntimeException {
        private static final long serialVersionUID = 1L;
        public final int id;
        UnsupportedAction(int id) {
            super(null, null, false, false);
            this.id = id;
        }
    }
}
