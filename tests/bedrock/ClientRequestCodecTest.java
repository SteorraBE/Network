package com.jaiden.steorra.core.network.bedrock;

import com.jaiden.steorra.core.network.bedrock.packet.BedrockPacketCodec;
import com.jaiden.steorra.core.network.bedrock.packet.ClientRequests;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ClientRequestCodecTest {
    @Test
    void protocol2259MinimalClientPayloadsConsumeExactlyOnePacket() {
        int[][] cases = {
            {0x05,4}, {0x12,17}, {0x23,10}, {0x2e,6}, {0x37,13}, {0x38,6}, {0x3c,1},
            {0x40,2}, {0x44,5}, {0x4a,10}, {0x4b,2}, {0x4e,13}, {0x5a,51}, {0x5c,1},
            {0x5e,1}, {0x5f,1}, {0x61,5}, {0x62,5}, {0x69,1}, {0x6d,5}, {0x75,2},
            {0x7d,5}, {0x83,2}, {0x84,43}, {0x85,3}, {0x87,2}, {0x8b,1}, {0x8c,2},
            {0x97,3}, {0x9a,2}, {0x9b,2}, {0xa3,2}, {0xab,10}, {0xad,1}, {0xaf,14},
            {0xb1,2}, {0xb2,3}, {0xb9,11}, {0xbe,3}, {0xc3,3}, {0x12f,4}, {0x132,14},
            {0x13b,41}, {0x141,3}, {0x143,2}, {0x149,22}, {0x14c,14}, {0x154,0},
            {0x156,1}, {0x157,5}, {0x15e,2}, {0x162,2}, {0x164,0}, {0x168,1},
            {0x169,9}, {0x16a,5}, {0x16f,3}
        };
        for (var sample : cases) {
            int id = sample[0], size = sample[1];
            String label = "0x" + Integer.toHexString(id);
            var bytes = Unpooled.buffer(size + 1).writeZero(size + 1);
            try {
                if (id == 0x38) bytes.setByte(3, 10);
                var payload = bytes.slice(0, size);
                var packet = assertDoesNotThrow(() -> BedrockPacketCodec.decode(id, payload), label);
                assertInstanceOf(ClientRequests.class, packet, label);
                assertEquals(id, packet.packetId(), label);
                assertFalse(payload.isReadable(), label);
                assertThrows(IllegalArgumentException.class, () -> BedrockPacketCodec.decode(id, bytes.duplicate()), label);
                if (size > 0) assertThrows(RuntimeException.class,
                        () -> BedrockPacketCodec.decode(id, bytes.slice(0, size - 1)), label);
            } finally {
                bytes.release();
            }
        }
    }
}
