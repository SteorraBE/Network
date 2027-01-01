package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockBinary;
import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public final class BedrockForms {
    public static final int REQUEST_PACKET = BedrockProtocol.MODAL_FORM_REQUEST_PACKET;
    public static final int RESPONSE_PACKET = BedrockProtocol.MODAL_FORM_RESPONSE_PACKET;

    public static final int SETTINGS_REQUEST = BedrockProtocol.SERVER_SETTINGS_REQUEST_PACKET;
    public static final int SETTINGS_RESPONSE = BedrockProtocol.SERVER_SETTINGS_RESPONSE_PACKET;

    private BedrockForms() {}

    public record SettingsRequest() implements BedrockPacket {
        @Override public int packetId() { return SETTINGS_REQUEST; }
    }

    public record SettingsResponse(String json) implements BedrockPacket {
        @Override public int packetId() { return SETTINGS_RESPONSE; }
    }

    public record Request(int id, String json) implements BedrockPacket {
        @Override public int packetId() { return REQUEST_PACKET; }
    }

    public record Response(int id, String value) implements BedrockPacket {
        @Override public int packetId() { return RESPONSE_PACKET; }
    }

    static ByteBuf encode(int id, String json) {
        ByteBuf output = Unpooled.buffer();
        BedrockBinary.writeUnsignedVarInt(output, id);
        BedrockBinary.writeString(output, json);
        return output;
    }

    static Response decode(ByteBuf input) {
        int id = BedrockBinary.readUnsignedVarInt(input);
        String value = input.readBoolean() ? BedrockBinary.readString(input, 1024) : null;
        if (input.readBoolean()) {
            input.readUnsignedByte();
            value = null;
        }
        if (input.isReadable()) throw new IllegalArgumentException("Trailing bytes in ModalFormResponse");
        return new Response(id, value);
    }
}
