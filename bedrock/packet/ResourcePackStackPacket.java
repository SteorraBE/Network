package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

import java.util.List;

public record ResourcePackStackPacket(
        boolean forcedToAccept,
        List<Entry> packs,
        String baseGameVersion,
        boolean experimentsEverToggled,
        boolean includeEditorPacks
) implements BedrockPacket {
    public ResourcePackStackPacket {
        packs = List.copyOf(packs);
    }

    public static ResourcePackStackPacket empty() {
        return new ResourcePackStackPacket(
                false,
                List.of(),
                BedrockProtocol.MINECRAFT_VERSION,
                false,
                false
        );
    }

    @Override
    public int packetId() {
        return BedrockProtocol.RESOURCE_PACK_STACK_PACKET;
    }

    public record Entry(String packId, String version, String subPackName) {
    }
}
