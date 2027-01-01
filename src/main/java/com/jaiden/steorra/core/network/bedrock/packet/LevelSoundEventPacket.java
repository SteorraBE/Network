package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockBinary;
import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public record LevelSoundEventPacket(String sound, Position position, int data, String actor,
                                    boolean baby, boolean global, long uniqueId, Position fireAt) implements BedrockPacket {
    @Override public int packetId() { return BedrockProtocol.LEVEL_SOUND_EVENT_PACKET; }

    public record Position(float x, float y, float z) {
        public Position {
            if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z))
                throw new IllegalArgumentException("Invalid sound position");
        }
        static Position read(ByteBuf in) { return new Position(in.readFloatLE(), in.readFloatLE(), in.readFloatLE()); }
        void write(ByteBuf out) { out.writeFloatLE(x).writeFloatLE(y).writeFloatLE(z); }
    }

    static LevelSoundEventPacket read(ByteBuf in) {
        var sound = BedrockBinary.readString(in, 128);
        var position = Position.read(in);
        int data = BedrockBinary.readVarInt(in);
        String actor = BedrockBinary.readString(in, 256);
        boolean baby = BedrockPacketCodec.readFlag(in);
        boolean global = BedrockPacketCodec.readFlag(in);
        long id = in.readLongLE();
        var target = BedrockPacketCodec.readFlag(in) ? Position.read(in) : null;
        if (in.isReadable()) throw new IllegalArgumentException("Trailing sound data");
        return new LevelSoundEventPacket(sound, position, data, actor, baby, global, id, target);
    }

    ByteBuf write() {
        var out = Unpooled.buffer();
        BedrockBinary.writeString(out, sound);
        position.write(out);
        BedrockBinary.writeVarInt(out, data);
        BedrockBinary.writeString(out, actor);
        out.writeBoolean(baby).writeBoolean(global).writeLongLE(uniqueId).writeBoolean(fireAt != null);
        if (fireAt != null) fireAt.write(out);
        return out;
    }
}
