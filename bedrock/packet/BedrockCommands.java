package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockBinary;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

import java.util.List;
import com.jaiden.steorra.api.command.CommandOverload;
import com.jaiden.steorra.api.command.CommandParameter;

public final class BedrockCommands {
    public static final int AVAILABLE_COMMANDS = 0x4c;
    public static final int COMMAND_REQUEST = 0x4d;
    private static final int NOT_CHEAT = 0x80;
    private static int symbol(CommandParameter.Type type) {
        return 0x100000 | switch (type) {
            case INTEGER -> 1;
            case FLOAT -> 3;
            case PLAYER -> 8;
            case STRING -> 56;
            case POSITION -> 65;
            case TEXT -> 70;
        };
    }

    private BedrockCommands() {}

    public record Request(String command, boolean playerOrigin) implements BedrockPacket {
        @Override public int packetId() { return COMMAND_REQUEST; }
    }

    public record Entry(String name, String description, boolean takesArguments, List<CommandOverload> overloads) {
        public Entry {
            overloads = overloads.isEmpty() ? List.of(takesArguments
                    ? new CommandOverload(CommandParameter.optional("arguments", CommandParameter.Type.TEXT))
                    : new CommandOverload()) : List.copyOf(overloads);
        }
        public Entry(String name, String description, boolean takesArguments) {
            this(name, description, takesArguments, List.of());
        }
    }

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
            BedrockBinary.writeUnsignedVarInt(output, entry.overloads().size());
            for (var overload : entry.overloads()) {
                output.writeBoolean(false);
                BedrockBinary.writeUnsignedVarInt(output, overload.parameters().size());
                for (var parameter : overload.parameters()) {
                    BedrockBinary.writeString(output, parameter.name());
                    output.writeIntLE(symbol(parameter.type())).writeBoolean(parameter.optional()).writeByte(0);
                }
            }
        }
        return output.writeZero(2);
    }
}
