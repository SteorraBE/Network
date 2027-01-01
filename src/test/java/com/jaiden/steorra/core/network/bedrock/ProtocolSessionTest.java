package com.jaiden.steorra.core.network.bedrock;

import com.jaiden.steorra.api.nbt.CompoundTag;
import com.jaiden.steorra.core.network.NetworkPolicy;
import com.jaiden.steorra.core.network.bedrock.packet.BedrockInventory;
import com.jaiden.steorra.core.network.bedrock.packet.BedrockPacketCodec;
import com.jaiden.steorra.core.network.bedrock.registry.BedrockBlockStateNbtCodec;
import com.jaiden.steorra.core.network.bedrock.auth.LoginFixture;
import com.jaiden.steorra.core.network.bedrock.crypto.BedrockEncryption;
import com.jaiden.steorra.core.network.bedrock.packet.BedrockPacket;
import com.jaiden.steorra.core.network.bedrock.packet.RequestChunkRadiusPacket;
import com.jaiden.steorra.core.network.bedrock.world.BedrockChunkSerializer;
import com.jaiden.steorra.core.network.bedrock.world.ChunkView;
import org.junit.jupiter.api.Test;

import javax.crypto.spec.SecretKeySpec;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ProtocolSessionTest {
    private static byte[] hex(String value) { return HexFormat.of().parseHex(value); }

    @Test void settings2259FixtureAndInvalidFraming() {
        var policy = new NetworkPolicy(Map.of());
        var transport = new TransportAuthenticationTest.Transport(false);
        var session = new ProtocolSession(transport, policy);
        for (String bad : List.of("", "00", "06c101", "ffffffff10", "03818001"))
            assertThrows(IllegalArgumentException.class, () -> session.handleBatch(hex(bad)));
        session.handleBatch(hex("06c101000008d3"));
        assertArrayEquals(hex("0d8f018000000000000000000000"), transport.sent.getFirst());
        assertEquals(1, policy.summary().connections());
        assertThrows(IllegalArgumentException.class, () -> session.handleBatch(hex("ff0190")));
        session.close();
        assertEquals(0, policy.summary().connections());
        assertThrows(IllegalArgumentException.class, () -> new NetworkPolicy(Map.of("protocol", 2260)));
    }

    @Test void authenticatedPacketsAndAdmissionAreScopedToOneSession() throws Exception {
        var fixture = new LoginFixture();
        var transport = new TransportAuthenticationTest.Transport(true);
        var packets = new ArrayList<BedrockPacket>();
        var stages = new ArrayList<ProtocolSession.Stage>();
        var policy = new NetworkPolicy(Map.of(), (connection, limits) ->
                new ProtocolSession(connection, fixture.service, limits) {
                    @Override protected void publish(Stage stage, int position) { stages.add(stage); }
                    @Override protected void onPacket(BedrockPacket packet) { packets.add(packet); }
                });
        var session = policy.host().open(transport, policy);
        TransportAuthenticationTest.login(session, transport, fixture.online("RS256", Map.of()));
        session.handleBatch(hex("ff03080200"));
        session.handleBatch(hex("ff03080300"));
        assertEquals(1, policy.summary().active());
        session.handleBatch(hex("ff03451010"));
        assertEquals(List.of(new RequestChunkRadiusPacket(8, 16)), packets);
        assertEquals(0, policy.summary().queued());
        session.close();
        session.close();
        assertEquals(0, policy.summary().active());
        assertEquals(0, policy.summary().connections());
        assertEquals(List.of(ProtocolSession.Stage.PACKS, ProtocolSession.Stage.ADMITTED,
                ProtocolSession.Stage.PLAYING, ProtocolSession.Stage.CLOSED), stages);
    }

    @Test void rawDeflateRejectsTruncationTrailingDataAndExcessExpansion() {
        byte[] payload = new byte[4096];
        byte[] compressed = BedrockCompression.compressZlib(payload);
        assertArrayEquals(payload, BedrockCompression.decompressZlib(compressed));
        for (int delta : new int[]{-1, 1})
            assertThrows(IllegalArgumentException.class, () -> BedrockCompression.decompressZlib(
                    Arrays.copyOf(compressed, compressed.length + delta)));
        byte[] oversized = BedrockCompression.compressZlib(new byte[(16 << 20) + 1]);
        assertThrows(IllegalArgumentException.class, () -> BedrockCompression.decompressZlib(oversized));
    }

    @Test void encryptedBatchCountersAdvanceAndRejectCorruption() {
        var key = new SecretKeySpec(new byte[32], "AES");
        var sender = new BedrockEncryption(key);
        var receiver = new BedrockEncryption(key);
        byte[] payload = hex("ff03451010");
        for (int i = 0; i < 3; i++) assertArrayEquals(payload, receiver.decrypt(sender.encrypt(payload)));
        byte[] altered = sender.encrypt(payload);
        altered[0] ^= 1;
        assertThrows(IllegalArgumentException.class, () -> receiver.decrypt(altered));
    }

    @Test void registryWireValuesComeFromHostData() {
        var properties = CompoundTag.builder().putBoolean("open", true).putInt("facing", 3).build();
        var encoded = BedrockBlockStateNbtCodec.encode("example:gate", properties, 7);
        var decoded = BedrockBlockStateNbtCodec.decode(encoded);
        assertEquals("example:gate", decoded.identifier());
        assertEquals(Map.of("open", true, "facing", 3), decoded.states());
        var reversed = CompoundTag.builder().putInt("facing", 3).putBoolean("open", true).build();
        assertEquals(BedrockBlockStateNbtCodec.networkHash("example:gate", properties),
                BedrockBlockStateNbtCodec.networkHash("example:gate", reversed));

        var entry = new BedrockInventory.ItemDefinition("a:b", 513, false, 2, CompoundTag.empty());
        var payload = BedrockPacketCodec.encode(new BedrockInventory.ItemRegistry(List.of(entry)));
        try {
            assertArrayEquals(hex("0103613a62010200040a0000"), io.netty.buffer.ByteBufUtil.getBytes(payload));
        } finally {
            payload.release();
        }
    }

    @Test void loginCapacityAndAuthenticationPermitsRecover() {
        var policy = new NetworkPolicy(Map.of());
        for (int i = 0; i < 32; i++) assertTrue(policy.beginAuthentication());
        assertFalse(policy.beginAuthentication());
        policy.endAuthentication();
        assertTrue(policy.beginAuthentication());
        for (int i = 0; i < 32; i++) policy.endAuthentication();
        var sessions = new ArrayList<ProtocolSession>();
        for (int i = 0; i <= 128; i++) {
            var session = new ProtocolSession(new TransportAuthenticationTest.Transport(false), policy);
            sessions.add(session);
            assertEquals(i < 128, policy.attach(session));
        }
        sessions.getFirst().close();
        assertTrue(policy.attach(sessions.getLast()));
        sessions.forEach(ProtocolSession::close);
        assertEquals(0, policy.summary().connections());
    }

    @Test void singleValueBlockAndBiomePalettesUseDifferentIdSpaces() {
        record Single(int value) implements ChunkView.Storage {
            public int bitsPerEntry() { return 0; }
            public int[] words() { return new int[0]; }
            public List<Integer> palette() { return List.of(value); }
        }
        var chunk = new ChunkView() {
            public int sectionCount() { return 1; }
            public int serializedSubChunkCount() { return 1; }
            public Section subChunkByIndex(int index) {
                return new Section() {
                    public int blockLayerCount() { return 1; }
                    public Storage blockLayer(int layer) { return new Single(2); }
                    public Storage biomes() { return new Single(3); }
                };
            }
        };
        var result = BedrockChunkSerializer.serialize(chunk, id -> id + 5);
        assertArrayEquals(hex("0801010e010600"), result.data());
    }
}
