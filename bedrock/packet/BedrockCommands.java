package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockBinary;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

import java.util.List;

public final class BedrockCommands {
    public static final int AVAILABLE_COMMANDS = 0x4c;
    public static final int COMMAND_REQUEST = 0x4d;
    private static final int NOT_CHEAT = 0x80;
    private static final int RAW_TEXT_SYMBOL = 0x100000 | 70;

    private BedrockCommands() {}

    public record Request(String command, boolean playerOrigin) implements BedrockPacket {
        @Override public int packetId() { return COMMAND_REQUEST; }
    }

    public record Entry(String name, String description, boolean takesArguments) {}

    public record Available(List<Entry> entries) implements BedrockPacket {
        public Available { entries = List.copyOf(entries); }
        @Override public int packetId() { return AVAILABLE_COMMANDS; }
    }

    static Request decodeRequest(ByteBuf input) {
        String command = BedrockBinary.readString(input, 1000);
        String origin = BedrockBinary.readString(input, 32);
        BedrockBinary.readUuid(input);
        BedrockBinary.readString(input, 39);
        input.readLongLE();
        boolean internal = input.readBoolean();
        BedrockBinary.readString(input, 128);
        if (input.isReadable()) throw new IllegalArgumentException("Unexpected trailing command data");
        return new Request(command, origin.equalsIgnoreCase("player") && !internal);
    }

    static ByteBuf encodeAvailable(Available packet) {
        ByteBuf output = Unpooled.buffer();
        output.writeZero(5);
        BedrockBinary.writeUnsignedVarInt(output, packet.entries().size());
        for (Entry entry : packet.entries()) {
            BedrockBinary.writeString(output, entry.name());
            BedrockBinary.writeString(output, entry.description());
            output.writeShortLE(NOT_CHEAT);
            BedrockBinary.writeString(output, "any");
            output.writeIntLE(-1);
            output.writeByte(0);
            output.writeByte(1).writeBoolean(false);
            output.writeByte(entry.takesArguments() ? 1 : 0);
            if (entry.takesArguments()) {
                BedrockBinary.writeString(output, "arguments");
                output.writeIntLE(RAW_TEXT_SYMBOL).writeBoolean(true).writeByte(0);
            }
        }
        return output.writeZero(2);
    }
}
