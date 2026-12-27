package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

import java.util.List;

public record ResourcePackClientResponsePacket(
        Status status,
        String responseType,
        List<String> packIds
) implements BedrockPacket {
    public ResourcePackClientResponsePacket {
        packIds = List.copyOf(packIds);
    }

    @Override
    public int packetId() {
        return BedrockProtocol.RESOURCE_PACK_CLIENT_RESPONSE_PACKET;
    }

    public enum Status {
        REFUSED(0),
        SEND_PACKS(1),
        HAVE_ALL_PACKS(2),
        COMPLETED(3);

        private final int wireValue;

        Status(int wireValue) {
            this.wireValue = wireValue;
        }

        public int wireValue() {
            return wireValue;
        }

        public static Status fromWireValue(int value) {
            for (Status status : values()) {
                if (status.wireValue == value) {
                    return status;
                }
            }
            throw new IllegalArgumentException("Unknown resource-pack response status " + value);
        }
    }
}
