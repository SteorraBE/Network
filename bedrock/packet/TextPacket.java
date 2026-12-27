package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

import java.util.List;

public record TextPacket(Type type, String source, String message, List<String> parameters, String xuid)
        implements BedrockPacket {
    public TextPacket {
        parameters = List.copyOf(parameters);
    }

    public static TextPacket chat(String source, String message, String xuid) {
        return new TextPacket(Type.CHAT, source, message, List.of(), xuid);
    }

    public static TextPacket announcement(String translation, String playerName) {
        return new TextPacket(Type.TRANSLATION, "", translation, List.of(playerName), "");
    }

    public static TextPacket raw(String message) {
        return new TextPacket(Type.RAW, "", message, List.of(), "");
    }

    @Override
    public int packetId() {
        return BedrockProtocol.TEXT_PACKET;
    }

    public enum Type { CHAT, TRANSLATION, RAW }
}
