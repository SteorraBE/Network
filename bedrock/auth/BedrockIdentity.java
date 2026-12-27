package com.jaiden.steorra.core.network.bedrock.auth;

import java.security.PublicKey;
import java.util.Map;
import java.util.UUID;

public record BedrockIdentity(
        String displayName,
        UUID identity,
        String xuid,
        String minecraftId,
        PublicKey identityPublicKey,
        Map<String, Object> clientData,
        boolean authenticated
) {
    public BedrockIdentity {
        clientData = Map.copyOf(clientData);
    }

    public String gameVersion() {
        Object value = clientData.get("GameVersion");
        return value instanceof String string ? string : "unknown";
    }

    public String deviceModel() {
        Object value = clientData.get("DeviceModel");
        return value instanceof String string ? string : "unknown";
    }
}
