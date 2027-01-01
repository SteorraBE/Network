package com.jaiden.steorra.core.network;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import com.jaiden.steorra.core.network.raknet.RakNetCodec;
import com.jaiden.steorra.core.network.raknet.RakNetSession;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.socket.DatagramPacket;
import io.netty.util.concurrent.ScheduledFuture;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

public final class RakNetPacketHandler extends SimpleChannelInboundHandler<DatagramPacket> {
    private static final int MAX_SESSIONS = 1024;
    private final RakNetCookie cookies = new RakNetCookie();
    private final NetworkPolicy policy;

    public RakNetPacketHandler() { this(new NetworkPolicy(Map.of())); }

    public RakNetPacketHandler(NetworkPolicy policy) { this.policy = policy; }

    private final Map<InetSocketAddress, RakNetSession> sessions = new ConcurrentHashMap<>();
    private ScheduledFuture<?> maintenanceTask;
    private ChannelHandlerContext context;

    @Override
    public void handlerAdded(ChannelHandlerContext ctx) {
        this.context = ctx;
        this.maintenanceTask = ctx.executor().scheduleAtFixedRate(this::tickSessions, 100, 100, TimeUnit.MILLISECONDS);
    }

    @Override
    public void handlerRemoved(ChannelHandlerContext ctx) {
        if (maintenanceTask != null) {
            maintenanceTask.cancel(false);
            maintenanceTask = null;
        }
        sessions.values().forEach(session -> session.close("network handler removed"));
        sessions.clear();
        context = null;
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, DatagramPacket packet) {
        policy.host().startSection("RakNet");
        policy.host().startSection("Inbound");
        try {
            handlePacket(ctx, packet);
        } catch (IllegalArgumentException | IndexOutOfBoundsException exception) {
            RakNetSession session = sessions.get(packet.sender());
            if (session != null) session.close("malformed packet");
        } catch (RuntimeException exception) {
            System.err.println("[RakNet] Unexpected network error from " + packet.sender());
            exception.printStackTrace();
            RakNetSession session = sessions.get(packet.sender());
            if (session != null) session.close("network error");
        } finally {
            policy.host().endSection("Inbound");
            policy.host().endSection("RakNet");
        }
    }

    public int connectedSessionCount() {
        int connected = 0;
        for (RakNetSession session : sessions.values()) {
            if (session.isConnected()) {
                connected++;
            }
        }
        return connected;
    }

    private void handlePacket(ChannelHandlerContext ctx, DatagramPacket packet) {
        ByteBuf input = packet.content().duplicate();
        if (!input.isReadable() || input.readableBytes() > RakNetConstants.MAX_MTU) {
            return;
        }

        InetSocketAddress sender = packet.sender();
        int packetId = input.getUnsignedByte(input.readerIndex());
        if (packetId == 1 || packetId == 2 || packetId == 5 || packetId == 7) {
            if (!policy.allowOffline(sender.getAddress(), System.nanoTime())) return;
        } else if (!sessions.containsKey(sender)
                || !policy.allow(sender.getAddress(), true, false, System.nanoTime())) {
            return;
        }
        switch (packetId) {
            case 0x01, 0x02 -> policy.host().time("UnconnectedPing",
                    () -> handleUnconnectedPing(ctx, sender, packet.recipient().getPort(), input));
            case 0x05 -> policy.host().time("OpenConnectionRequest1",
                    () -> handleOpenConnectionRequest1(ctx, sender, input));
            case 0x07 -> policy.host().time("OpenConnectionRequest2",
                    () -> handleOpenConnectionRequest2(ctx, sender, input));
            case 0xA0 -> policy.host().time("NACK", () -> handleAckNack(sender, input, true));
            case 0xC0 -> policy.host().time("ACK", () -> handleAckNack(sender, input, false));
            default -> {
                if (packetId >= 0x80 && packetId <= 0x8F) {
                    RakNetSession session = sessions.get(sender);
                    if (session != null && !session.isClosed()) {
                        policy.host().time("ConnectedDatagram", () -> session.handleDatagram(input));
                    }
                }
            }
        }
    }

    private void handleUnconnectedPing(ChannelHandlerContext ctx, InetSocketAddress sender, int serverPort, ByteBuf input) {
        if (input.readableBytes() < 25) {
            return;
        }
        input.readUnsignedByte();
        long clientTime = input.readLong();
        if (!readAndValidateMagic(input)) {
            return;
        }

        String advertisement = RakNetInfo.advertisement(
                policy.host().name(),
                BedrockProtocol.PROTOCOL_VERSION,
                BedrockProtocol.MINECRAFT_VERSION,
                policy.host().online(connectedSessionCount()),
                policy.maxPlayers(),
                "world",
                "Survival",
                serverPort,
                serverPort
        );
        byte[] advertisementBytes = advertisement.getBytes(StandardCharsets.UTF_8);

        ByteBuf output = Unpooled.buffer(35 + advertisementBytes.length);
        output.writeByte(0x1C);
        output.writeLong(clientTime);
        output.writeLong(RakNetInfo.SERVER_GUID);
        output.writeBytes(RakNetConstants.magic());
        output.writeShort(advertisementBytes.length);
        output.writeBytes(advertisementBytes);
        send(ctx, sender, output);
    }

    private void handleOpenConnectionRequest1(ChannelHandlerContext ctx, InetSocketAddress sender, ByteBuf input) {
        int datagramLength = input.readableBytes();
        if (datagramLength < 18) {
            return;
        }

        input.readUnsignedByte();
        if (!readAndValidateMagic(input)) {
            return;
        }
        int rakNetVersion = input.readUnsignedByte();
        if (rakNetVersion != RakNetConstants.RAKNET_PROTOCOL_VERSION) {
            ByteBuf incompatible = Unpooled.buffer(26);
            incompatible.writeByte(0x19);
            incompatible.writeByte(RakNetConstants.RAKNET_PROTOCOL_VERSION);
            incompatible.writeBytes(RakNetConstants.magic());
            incompatible.writeLong(RakNetInfo.SERVER_GUID);
            send(ctx, sender, incompatible);
            return;
        }

        int mtu = clampMtu(datagramLength + RakNetConstants.IPV4_UDP_HEADER_SIZE);
        ByteBuf output = Unpooled.buffer(32);
        output.writeByte(0x06);
        output.writeBytes(RakNetConstants.magic());
        output.writeLong(RakNetInfo.SERVER_GUID);
        output.writeBoolean(true);
        output.writeInt(cookies.issue(sender, System.nanoTime()));
        output.writeShort(mtu);
        send(ctx, sender, output);
    }

    private void handleOpenConnectionRequest2(ChannelHandlerContext ctx, InetSocketAddress sender, ByteBuf input) {
        if (input.readableBytes() < 39) return;
        input.skipBytes(1);
        if (!readAndValidateMagic(input)) return;
        int cookie = input.readInt();
        if (input.readUnsignedByte() != 0 || !cookies.valid(sender, cookie, System.nanoTime())) return;
        int version = input.getUnsignedByte(input.readerIndex());
        int addressBytes = switch (version) {
            case 4 -> 7;
            case 6 -> 29;
            default -> 0;
        };
        if (addressBytes == 0 || input.readableBytes() != addressBytes + 10) return;
        input.skipBytes(addressBytes);
        int mtu = clampMtu(input.readUnsignedShort());
        long clientGuid = input.readLong();

        if (!sessions.containsKey(sender) && sessions.size() >= MAX_SESSIONS) {
            return;
        }

        if (!policy.allow(sender.getAddress(), false, true, System.nanoTime())) return;
        RakNetSession oldSession = sessions.remove(sender);
        if (oldSession != null) {
            oldSession.close("new handshake");
        }
        RakNetSession session = new RakNetSession(ctx, sender, mtu, clientGuid, policy);
        if (!session.tryAdmit()) {
            session.close("admission limit");
            return;
        }
        sessions.put(sender, session);

        ByteBuf output = Unpooled.buffer(64);
        output.writeByte(0x08);
        output.writeBytes(RakNetConstants.magic());
        output.writeLong(RakNetInfo.SERVER_GUID);
        RakNetCodec.writeAddress(output, sender);
        output.writeShort(mtu);
        output.writeBoolean(false);
        send(ctx, sender, output);
        System.out.println("[RakNet] OpenConnectionReply2 -> " + sender + " mtu=" + mtu + " guid=" + clientGuid);
    }

    private void handleAckNack(InetSocketAddress sender, ByteBuf input, boolean nack) {
        RakNetSession session = sessions.get(sender);
        if (session == null) {
            return;
        }
        input.readUnsignedByte();
        session.handleAcknowledgement(input, nack);
    }

    private static boolean readAndValidateMagic(ByteBuf input) {
        if (input.readableBytes() < RakNetConstants.magicLength()) {
            return false;
        }
        byte[] magic = new byte[RakNetConstants.magicLength()];
        input.readBytes(magic);
        return Arrays.equals(magic, RakNetConstants.magic());
    }

    private static int clampMtu(int mtu) {
        return Math.max(RakNetConstants.MIN_MTU, Math.min(mtu, RakNetConstants.MAX_MTU));
    }

    private static void send(ChannelHandlerContext ctx, InetSocketAddress sender, ByteBuf buffer) {
        ctx.writeAndFlush(new DatagramPacket(buffer, sender));
    }

    private void tickSessions() {
        if (context == null) {
            return;
        }

        policy.host().startSection("RakNet");
        policy.host().startSection("Maintenance");
        try {
            long now = System.currentTimeMillis();
            sessions.entrySet().removeIf(entry -> {
                RakNetSession session = entry.getValue();
                session.tick(now);
                return session.isClosed();
            });
        } finally {
            policy.host().endSection("Maintenance");
            policy.host().endSection("RakNet");
        }
    }
}
