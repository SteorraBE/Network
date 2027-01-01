package com.jaiden.steorra.core.network;

import com.jaiden.steorra.core.network.raknet.RakNetSession;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.embedded.EmbeddedChannel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RakNetBufferTest {
    private static final int LIMIT = 64 * 1024 * 1024;
    private final NetworkPolicy policy = new NetworkPolicy(Map.of());
    private final EmbeddedChannel channel = new EmbeddedChannel(new ChannelInboundHandlerAdapter());
    private final RakNetSession session = new RakNetSession(channel.pipeline().firstContext(),
            new InetSocketAddress("127.0.0.1", 19132), 1200, 0, policy);
    private int sequence;

    @AfterEach
    void cleanup() {
        session.close("finished");
        channel.finishAndReleaseAll();
        assertFree();
    }

    private void assertFree() {
        policy.reserveIncoming(LIMIT);
        policy.releaseIncoming(LIMIT);
    }

    @Test
    void reliableOrderedDisconnectWaitsForMissingFrame() {
        ordered(1, 0x15);
        assertFalse(session.isClosed());
        ordered(0, 0x03);
        assertTrue(session.isClosed());
        assertFree();
    }

    private void ordered(int order, int payload) {
        var buffer = Unpooled.buffer();
        try {
            buffer.writeByte(0x80).writeMediumLE(sequence++).writeByte(3 << 5).writeShort(8)
                    .writeMediumLE(order).writeMediumLE(order).writeByte(0).writeByte(payload);
            session.handleDatagram(buffer);
        } finally {
            buffer.release();
        }
    }

    private void frame(int parts, int index, byte... data) {
        var buffer = Unpooled.buffer();
        try {
            buffer.writeByte(0x80).writeMediumLE(sequence++).writeByte(parts == 0 ? 0 : 16)
                    .writeShort(data.length * 8);
            if (parts != 0) buffer.writeInt(parts).writeShort(1).writeInt(index);
            session.handleDatagram(buffer.writeBytes(data));
        } finally {
            buffer.release();
        }
    }

    @Test
    void completionReleasesMetadataAndIgnoresDuplicates() {
        frame(2, 1, (byte) 0);
        frame(2, 1, (byte) 0);
        assertThrows(IllegalArgumentException.class, () -> policy.reserveIncoming(LIMIT - 2));
        frame(2, 0, (byte) 0x15);
        assertTrue(session.isClosed());
        assertFree();
    }

    @Test
    void expiredFragmentsReleaseBudgetWhileConnected() {
        var request = new byte[18];
        request[0] = 9;
        frame(0, 0, request);
        frame(0, 0, (byte) 0x13);
        assertTrue(session.isConnected());
        frame(2, 0, (byte) 3);
        session.tick(System.currentTimeMillis() + 10001);
        assertFalse(session.isClosed());
        assertFree();
    }

    @Test
    void invalidFragmentsAndInsufficientBudgetLeaveNoReservation() {
        assertThrows(IllegalArgumentException.class, () -> frame(2, 0));
        assertThrows(IllegalArgumentException.class, () -> frame(2049, 0, (byte) 3));
        policy.reserveIncoming(LIMIT - 1);
        try {
            assertThrows(IllegalArgumentException.class, () -> frame(2, 0, (byte) 3));
        } finally {
            policy.releaseIncoming(LIMIT - 1);
        }
        assertFree();
        frame(2, 0, (byte) 3);
    }

    @Test
    void handshakeHasAnAbsoluteDeadline() throws InterruptedException {
        long deadline = System.currentTimeMillis() + RakNetConstants.HANDSHAKE_TIMEOUT_MILLIS + 1;
        Thread.sleep(10);
        frame(0, 0, (byte) 3);
        var shortPacket = Unpooled.wrappedBuffer(new byte[]{(byte) 0x80});
        try {
            session.handleDatagram(shortPacket);
            session.handleAcknowledgement(shortPacket, false);
        } finally {
            shortPacket.release();
        }
        session.tick(deadline);
        assertTrue(session.isClosed());
    }
}
