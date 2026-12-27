package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockBinary;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.jose4j.json.JsonUtil;
import org.jose4j.lang.JoseException;

import java.util.List;
import java.util.Map;

public final class BedrockForms {
    public static final int REQUEST_PACKET = 0x64;
    public static final int RESPONSE_PACKET = 0x65;

    public static final int SETTINGS_REQUEST = 0x66;
    public static final int SETTINGS_RESPONSE = 0x67;

    private BedrockForms() {}

    public record SettingsRequest() implements BedrockPacket {
        @Override public int packetId() { return SETTINGS_REQUEST; }
    }

    public record SettingsResponse(String json) implements BedrockPacket {
        @Override public int packetId() { return SETTINGS_RESPONSE; }
    }

    public static SettingsResponse settings(com.jaiden.steorra.api.world.World world, boolean pvp) {
        var rules = world.rules();
        String border = rules.borderRadius() == 0 ? "Unlimited" : rules.borderRadius() + " blocks";
        String text = "World: " + world.name() + "\nBorder radius: " + border
                + "\nPvP: " + (pvp ? "On" : "Off")
                + "\nFall damage: " + (rules.fallDamage() ? "On" : "Off")
                + "\nNatural regeneration: " + (rules.naturalRegeneration() ? "On" : "Off");
        return new SettingsResponse(JsonUtil.toJson(Map.of("type", "custom_form", "title", "Server settings",
                "content", List.of(Map.of("type", "label", "text", text)))));
    }

    public record Request(int id, String json) implements BedrockPacket {
        @Override public int packetId() { return REQUEST_PACKET; }
    }

    public record Response(int id, String value) implements BedrockPacket {
        @Override public int packetId() { return RESPONSE_PACKET; }
    }

    public static Request buttons(int id, com.jaiden.steorra.api.plugin.PluginScreen.Form form) {
        return new Request(id, JsonUtil.toJson(Map.of("type", "form", "title", form.title(),
                "content", form.body(), "buttons", form.buttons().stream().map(s -> Map.of("text", s)).toList())));
    }

    public static Request rename(int id, String name) {
        var field = Map.of("type", "input", "text", "New name (1 level)", "default", name,
                "placeholder", "Leave blank to remove the name");
        return new Request(id, JsonUtil.toJson(Map.of("type", "custom_form", "title", "Anvil", "content", List.of(field))));
    }

    public static String singleInput(String response) {
        try {
            var form = JsonUtil.parseJson("{\"fields\":" + response + "}");
            if (form.size() == 1 && form.get("fields") instanceof List<?> fields && fields.size() == 1
                    && fields.getFirst() instanceof String value) return value;
        } catch (JoseException | IllegalArgumentException invalid) {
            return null;
        }
        return null;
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
