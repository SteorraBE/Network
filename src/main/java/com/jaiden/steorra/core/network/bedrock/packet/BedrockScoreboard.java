package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockBinary;
import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

import java.util.List;

public final class BedrockScoreboard {
    private static final String OBJECTIVE = "steorra";
    private BedrockScoreboard() {}

    public record Display(String title) implements BedrockPacket {
        @Override public int packetId() { return BedrockProtocol.SET_DISPLAY_OBJECTIVE_PACKET; }
    }

    public record Remove() implements BedrockPacket {
        @Override public int packetId() { return BedrockProtocol.REMOVE_OBJECTIVE_PACKET; }
    }

    public record Entry(long id, int score, String text) {
        public static Entry remove(long id) { return new Entry(id, 0, null); }
    }

    public record Scores(List<Entry> entries) implements BedrockPacket {
        public Scores { entries = List.copyOf(entries); }
        @Override public int packetId() { return BedrockProtocol.SET_SCORE_PACKET; }
    }

    static ByteBuf encode(Display display) {
        var out = Unpooled.buffer();
        BedrockBinary.writeString(out, "sidebar");
        BedrockBinary.writeString(out, OBJECTIVE);
        BedrockBinary.writeString(out, display.title());
        BedrockBinary.writeString(out, "dummy");
        BedrockBinary.writeVarInt(out, 0);
        return out;
    }

    static ByteBuf encode(Remove remove) {
        var out = Unpooled.buffer();
        BedrockBinary.writeString(out, OBJECTIVE);
        return out;
    }

    static ByteBuf encode(Scores scores) {
        var out = Unpooled.buffer();
        BedrockBinary.writeUnsignedVarInt(out, scores.entries().size());
        for (var entry : scores.entries()) {
            boolean remove = entry.text() == null;
            BedrockBinary.writeUnsignedVarInt(out, remove ? 0 : 3);
            BedrockBinary.writeString(out, remove ? "remove" : "changefakeplayer");
            BedrockBinary.writeVarLong(out, entry.id());
            if (remove) out.writeBoolean(true);
            BedrockBinary.writeString(out, OBJECTIVE);
            if (!remove) {
                out.writeIntLE(entry.score());
                BedrockBinary.writeString(out, entry.text());
            }
        }
        return out;
    }
}
