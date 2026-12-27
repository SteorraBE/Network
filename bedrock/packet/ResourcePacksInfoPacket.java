package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

import java.util.List;
import java.util.UUID;

public record ResourcePacksInfoPacket(
        boolean forcedToAccept,
        boolean hasAddonPacks,
        boolean scriptingEnabled,
        boolean vibrantVisualsForceDisabled,
        UUID worldTemplateId,
        String worldTemplateVersion,
        List<Entry> packs
) implements BedrockPacket {
    public ResourcePacksInfoPacket {
        packs = List.copyOf(packs);
    }

    public static ResourcePacksInfoPacket empty() {
        return new ResourcePacksInfoPacket(
                false,
                false,
                false,
                false,
                new UUID(0L, 0L),
                "",
                List.of()
        );
    }

    @Override
    public int packetId() {
        return BedrockProtocol.RESOURCE_PACKS_INFO_PACKET;
    }

    public record Entry(String packId, String version, long size) {
    }
}
