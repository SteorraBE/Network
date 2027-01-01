package com.jaiden.steorra.core.network;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import com.jaiden.steorra.core.network.raknet.RakNetSession;
import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.channel.nio.NioIoHandler;
import io.netty.channel.socket.nio.NioDatagramChannel;
import org.junit.jupiter.api.Test;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class RakNetLoopbackTest {
    @Test
    void unfinishedHandshakeTimesOutAndCancelsPendingAcknowledgements() {
        var channel = new EmbeddedChannel(new ChannelInboundHandlerAdapter());
        try {
            var session = new RakNetSession(channel.pipeline().firstContext(), new InetSocketAddress("127.0.0.1", 1234),
                    1200, 1);
            var early = Unpooled.wrappedBuffer(new byte[]{(byte) 0x80, 0, 0, 0, 0, 0, 8, 0x13});
            try {
                session.handleDatagram(early);
                assertFalse(session.isConnected());
                session.tick(System.currentTimeMillis() + RakNetConstants.HANDSHAKE_TIMEOUT_MILLIS + 1);
                assertTrue(session.isClosed());
                assertFalse(session.canSendChunks());
                session.handleDatagram(early.resetReaderIndex());
                session.close("already closed");
                channel.advanceTimeBy(1, TimeUnit.SECONDS);
                channel.runScheduledPendingTasks();
                assertNull(channel.readOutbound());
            } finally {
                early.release();
            }
        } finally {
            channel.finishAndReleaseAll();
        }
    }

    @Test
    void sharedAddressPeersRecoverFromLossAndReconnectIndependently() throws Exception {
        var group = new MultiThreadIoEventLoopGroup(1, NioIoHandler.newFactory());
        var handler = new RakNetPacketHandler();
        try {
            var channel = new Bootstrap().group(group).channel(NioDatagramChannel.class).handler(handler)
                    .bind(new InetSocketAddress("127.0.0.1", 0)).sync().channel();
            var address = (InetSocketAddress) channel.localAddress();
            try (var first = new Peer(address); var second = new Peer(address)) {
                first.connect(true);
                second.connect(false);
                assertEquals(2, handler.connectedSessionCount());
                first.disconnect();
                second.ping();
                assertEquals(1, handler.connectedSessionCount());
                first.connect(false);
                assertEquals(2, handler.connectedSessionCount());
                first.disconnect();
                second.disconnect();
                if (Boolean.getBoolean("steorra.soak")) {
                    for (int i = 0; i < 20; i++) {
                        if (i == 10) Thread.sleep(1100);
                        first.connect(false);
                        first.ping();
                        first.disconnect();
                    }
                }
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
                while (handler.connectedSessionCount() != 0 && System.nanoTime() < deadline) Thread.sleep(5);
                assertEquals(0, handler.connectedSessionCount());
            } finally {
                channel.close().sync();
            }
        } finally {
            group.shutdownGracefully(0, 2, TimeUnit.SECONDS).sync();
        }
    }

    private static final class Peer implements AutoCloseable {
        final DatagramSocket socket;
        int sequence;

        Peer(InetSocketAddress address) throws Exception {
            socket = new DatagramSocket(new InetSocketAddress("127.0.0.1", 0));
            socket.connect(address);
            socket.setSoTimeout(3000);
        }

        void connect(boolean loss) throws Exception {
            sequence = 0;
            long guid = socket.getLocalPort();
            var first = ByteBuffer.allocate(1172).put((byte) 5).put(RakNetConstants.magic())
                    .put((byte) RakNetConstants.RAKNET_PROTOCOL_VERSION);
            send(first.array());
            var reply = ByteBuffer.wrap(receive(6));
            assertEquals(1, reply.get(25));
            int cookie = reply.getInt(26);
            short mtu = reply.getShort(30);
            assertEquals(1200, mtu);
            send(ByteBuffer.allocate(39).put((byte) 7).put(RakNetConstants.magic()).putInt(cookie)
                    .put((byte) 0).put((byte) 4).putInt(~0x7f000001).putShort((short) socket.getPort())
                    .putShort(mtu).putLong(guid).array());
            receive(8);
            frame(ByteBuffer.allocate(18).put((byte) 9).putLong(guid).putLong(1).put((byte) 0).array());
            byte[] accepted = receive(0x80);
            assertEquals(0x10, accepted[14]);
            if (loss) {
                assertArrayEquals(accepted, receive(0x80));
                acknowledge(accepted, true);
                assertArrayEquals(accepted, receive(0x80));
            }
            acknowledge(accepted, false);
            frame(new byte[]{0x13});
            frame(ByteBuffer.allocate(8).put((byte) 0xfe).put((byte) 6).put((byte) 0xc1).put((byte) 1)
                    .putInt(BedrockProtocol.PROTOCOL_VERSION).array());
            var settings = receive(0x80);
            assertEquals(0xfe, settings[14] & 255);
            assertEquals(BedrockProtocol.NETWORK_SETTINGS_PACKET, settings[16] & 255);
            assertEquals(1, settings[17]);
            acknowledge(settings, false);
        }

        void ping() throws Exception {
            frame(ByteBuffer.allocate(9).put((byte) 0).putLong(9876).array());
            var pong = ByteBuffer.wrap(receive(0x80));
            assertEquals(3, pong.get(7));
            assertEquals(9876, pong.getLong(8));
        }

        void disconnect() throws Exception {
            frame(new byte[]{0x15});
        }

        void frame(byte[] bytes) throws Exception {
            send(ByteBuffer.allocate(7 + bytes.length).put((byte) 0x80).put((byte) sequence++).putShort((short) 0)
                    .put((byte) 0).putShort((short) (bytes.length * 8)).put(bytes).array());
        }

        void acknowledge(byte[] datagram, boolean negative) throws Exception {
            send(new byte[]{(byte) (negative ? 0xa0 : 0xc0), 0, 1, 1, datagram[1], datagram[2], datagram[3]});
        }

        void send(byte[] bytes) throws Exception {
            socket.send(new DatagramPacket(bytes, bytes.length));
        }

        byte[] receive(int id) throws Exception {
            var packet = new DatagramPacket(new byte[1500], 1500);
            for (int i = 0; i < 20; i++) {
                packet.setLength(1500);
                socket.receive(packet);
                if ((packet.getData()[0] & 255) == id) return Arrays.copyOf(packet.getData(), packet.getLength());
            }
            throw new AssertionError("Missing RakNet reply " + id);
        }

        @Override public void close() { socket.close(); }
    }
}
