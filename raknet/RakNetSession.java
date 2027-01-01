package com.jaiden.steorra.core.network.raknet;

import com.jaiden.steorra.core.TimingsProfiler;
import com.jaiden.steorra.core.network.NetworkPolicy;
import com.jaiden.steorra.core.network.RakNetConstants;
import com.jaiden.steorra.core.network.RakNetInfo;
import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import com.jaiden.steorra.core.network.bedrock.BedrockSession;
import com.jaiden.steorra.core.network.bedrock.BedrockTransport;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.socket.DatagramPacket;

import java.net.InetSocketAddress;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Deque;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public final class RakNetSession implements BedrockTransport {
    private static final int MAX_ORDER_CHANNELS = 32;
    private static final int MAX_RECEIVED_DATAGRAM_HISTORY = 8192;
    private static final int MAX_RELIABLE_HISTORY = 8192;
    private static final int MAX_SPLIT_COUNT = 4096;
    private static final int MAX_BUFFERED_BYTES = 16 * 1024 * 1024;
    private static final int ORDERED_OVERHEAD = 256;
    private static final int MAX_INCOMING_PARTS = 2048;
    private final NetworkPolicy policy;
    private int orderedCount;
    private int bufferedBytes;
    private static final int MAX_REASSEMBLED_BYTES = 16 * 1024 * 1024;
    private static final long SPLIT_TIMEOUT_MILLIS = 10_000;
    private static final int MAX_IN_FLIGHT_RELIABLE_DATAGRAMS = 512;
    private static final int MAX_PENDING_RELIABLE_FRAMES = 8192;
    private static final long MIN_RETRANSMIT_TIMEOUT_MILLIS = 200;
    private static final long MAX_RETRANSMIT_TIMEOUT_MILLIS = 3_000;

    private enum State {
        CONNECTING,
        REQUEST_ACCEPTED,
        CONNECTED,
        CLOSED
    }

    private final ChannelHandlerContext context;
    private final InetSocketAddress remoteAddress;
    private final int mtu;
    private final long clientGuid;
    private final BedrockSession bedrockSession;

    private final LinkedHashMap<Integer, Boolean> receivedDatagrams = new LinkedHashMap<>();
    private final LinkedHashMap<Integer, Boolean> receivedReliableFrames = new LinkedHashMap<>();
    private final Map<Integer, SentDatagram> sentDatagrams = new HashMap<>();
    private final Deque<RakNetFrame> pendingReliableFrames = new ArrayDeque<>();
    private final Map<Integer, SplitAccumulator> splitPackets = new HashMap<>();
    private final List<Map<Integer, List<RakNetFrame>>> orderedBuffers = new ArrayList<>(MAX_ORDER_CHANNELS);
    private final int[] expectedOrderIndex = new int[MAX_ORDER_CHANNELS];
    private final int[] latestSequenceIndex = new int[MAX_ORDER_CHANNELS];
    private final int[] outgoingOrderIndex = new int[MAX_ORDER_CHANNELS];

    private volatile State state = State.CONNECTING;
    private static final int ACK_DELAY_MILLIS = 10;
    private final int[] pendingAcks = new int[128];
    private int ackCount;
    private ScheduledFuture<?> ackTask;
    private int highestIncomingDatagram = -1;
    private int outgoingDatagramSequence;
    private int outgoingReliableIndex;
    private final int[] outgoingSequenceIndex = new int[MAX_ORDER_CHANNELS];
    private int outgoingSplitId;
    private final long openedMillis = System.currentTimeMillis();
    private long lastReceiveMillis = openedMillis;
    private volatile double smoothedRttMillis = -1.0;
    private volatile long retransmissions;
    private double rttVarianceMillis;
    private long retransmitTimeoutMillis = RakNetConstants.RETRANSMIT_TIMEOUT_MILLIS;

    public RakNetSession(ChannelHandlerContext context, InetSocketAddress remoteAddress, int mtu, long clientGuid) {
        this(context, remoteAddress, mtu, clientGuid, NetworkPolicy.current());
    }

    public RakNetSession(ChannelHandlerContext context, InetSocketAddress remoteAddress, int mtu, long clientGuid,
                         NetworkPolicy policy) {
        this.policy = policy;
        this.context = context;
        this.remoteAddress = remoteAddress;
        this.mtu = Math.max(RakNetConstants.MIN_MTU, Math.min(mtu, RakNetConstants.MAX_MTU));
        this.clientGuid = clientGuid;
        this.bedrockSession = new BedrockSession(this, policy);
        Arrays.fill(this.latestSequenceIndex, -1);
        for (int i = 0; i < MAX_ORDER_CHANNELS; i++) {
            this.orderedBuffers.add(new HashMap<>());
        }
    }

    @Override
    public InetSocketAddress remoteAddress() {
        return remoteAddress;
    }

    public boolean tryAdmit() {
        return !isClosed() && policy.attach(bedrockSession);
    }

    public int mtu() {
        return mtu;
    }

    public long clientGuid() {
        return clientGuid;
    }

    @Override
    public boolean scheduleNanos(Runnable task, long delay) {
        if (isClosed()) return false;
        context.executor().schedule(task, delay, TimeUnit.NANOSECONDS);
        return true;
    }

    @Override
    public void execute(Runnable task) {
        context.executor().execute(task);
    }

    public boolean isConnected() {
        return state == State.CONNECTED;
    }

    @Override
    public boolean isClosed() {
        return state == State.CLOSED;
    }

    public void handleDatagram(ByteBuf datagram) {
        if (isClosed()) return;
        if (datagram.readableBytes() < 8) {
            return;
        }

        int flags = datagram.readUnsignedByte();
        if ((flags & 0xe0) != 0x80) {
            return;
        }

        int sequence = RakNetCodec.readUnsignedTriadLE(datagram);
        queueAck(sequence);

        if (receivedDatagrams.putIfAbsent(sequence, Boolean.TRUE) != null) {
            return;
        }
        trimHistory(receivedDatagrams, MAX_RECEIVED_DATAGRAM_HISTORY);
        detectMissingDatagrams(sequence);

        TimingsProfiler.startSection("Frames");
        try {
            int frames = 0;
            while (datagram.isReadable() && !isClosed()) {
                if (++frames > 256) throw new IllegalArgumentException("RakNet frame limit");
                RakNetFrame frame = decodeFrame(datagram);
                receiveFrame(frame);
            }
            if (!isClosed()) lastReceiveMillis = System.currentTimeMillis();
        } finally {
            TimingsProfiler.endSection("Frames");
        }
    }

    public void handleAcknowledgement(ByteBuf packet, boolean negative) {
        if (isClosed()) return;
        if (packet.readableBytes() < 2) {
            return;
        }

        int recordCount = packet.readUnsignedShort();
        if (recordCount > 4096) {
            throw new IllegalArgumentException("RakNet ACK/NACK record count is too large");
        }

        int expanded = 0;
        for (int i = 0; i < recordCount; i++) {
            if (!packet.isReadable()) {
                throw new IllegalArgumentException("Truncated RakNet ACK/NACK packet");
            }
            boolean single = packet.readUnsignedByte() != 0;
            if (single) {
                if (packet.readableBytes() < 3) {
                    throw new IllegalArgumentException("Truncated RakNet ACK/NACK record");
                }
                if (++expanded > 4096) throw new IllegalArgumentException("RakNet ACK/NACK limit");
                onAcknowledgedSequence(RakNetCodec.readUnsignedTriadLE(packet), negative);
                continue;
            }

            if (packet.readableBytes() < 6) {
                throw new IllegalArgumentException("Truncated RakNet ACK/NACK range");
            }
            int start = RakNetCodec.readUnsignedTriadLE(packet);
            int end = RakNetCodec.readUnsignedTriadLE(packet);
            int current = start;
            while (true) {
                onAcknowledgedSequence(current, negative);
                if (++expanded > 4096) {
                    throw new IllegalArgumentException("RakNet ACK/NACK expands to too many sequences");
                }
                if (current == end) {
                    break;
                }
                current = RakNetCodec.incrementTriad(current);
            }
        }
        if (expanded > 0 && !packet.isReadable()) lastReceiveMillis = System.currentTimeMillis();
    }

    public void tick(long nowMillis) {
        if (state == State.CLOSED) {
            return;
        }

        bedrockSession.checkConnection();
        if (state == State.CLOSED) return;
        long timeout = state == State.CONNECTED
                ? RakNetConstants.SESSION_TIMEOUT_MILLIS
                : RakNetConstants.HANDSHAKE_TIMEOUT_MILLIS;
        if (nowMillis - (state == State.CONNECTED ? lastReceiveMillis : openedMillis) > timeout) {
            close("timeout");
            return;
        }

        splitPackets.values().removeIf(group -> {
            if (nowMillis - group.createdAtMillis <= SPLIT_TIMEOUT_MILLIS) return false;
            releaseBytes(group.reservedBytes());
            return true;
        });

        List<Integer> abandon = new ArrayList<>();
        for (Map.Entry<Integer, SentDatagram> entry : sentDatagrams.entrySet()) {
            SentDatagram sent = entry.getValue();
            if (nowMillis - sent.lastSendMillis < retransmitTimeoutMillis) {
                continue;
            }
            if (sent.attempts >= RakNetConstants.MAX_RETRANSMIT_ATTEMPTS) {
                abandon.add(entry.getKey());
                continue;
            }
            retransmit(sent, nowMillis);
        }
        for (Integer sequence : abandon) {
            sentDatagrams.remove(sequence);
        }
        if (!abandon.isEmpty()) {
            close("retransmit limit");
        }
    }

    public void sendReliableOrdered(byte[] payload) {
        send(payload, RakNetReliability.RELIABLE_ORDERED, 0);
    }

    @Override
    public void sendBatch(byte[] batch) {
        byte[] payload = new byte[1 + batch.length];
        payload[0] = (byte) BedrockProtocol.RAKNET_FRAME_ID;
        System.arraycopy(batch, 0, payload, 1, batch.length);
        sendReliableOrdered(payload);
    }

    @Override
    public String transportName() { return "RakNet"; }

    @Override
    public String connectionMetrics() {
        double rtt = smoothedRttMillis;
        return "RakNet | RTT " + (rtt < 0 ? "pending" : Math.round(rtt) + " ms")
                + " | Retransmissions " + retransmissions + " | MTU " + mtu;
    }

    @Override
    public int chunkStreamByteBudget() {
        return terrainBudget(smoothedRttMillis, sentDatagrams.size(), mtu);
    }

    static int terrainBudget(double rtt, int inFlight, int mtu) {
        int available = MAX_IN_FLIGHT_RELIABLE_DATAGRAMS - inFlight - 16;
        if (available <= 0) return 0;
        int limit = rtt >= 300 ? 8192 : rtt >= 150 ? 16384 : 32768;
        if (inFlight >= MAX_IN_FLIGHT_RELIABLE_DATAGRAMS / 2) limit /= 2;
        return Math.min(limit, available * (mtu - 64));
    }

    @Override
    public boolean canSendChunks() {
        return !isClosed() && context.channel().isWritable() && pendingReliableFrames.isEmpty()
                && sentDatagrams.size() < MAX_IN_FLIGHT_RELIABLE_DATAGRAMS;
    }

    public void sendUnreliable(byte[] payload) {
        send(payload, RakNetReliability.UNRELIABLE, 0);
    }

    @Override
    public void close(String reason) {
        if (state == State.CLOSED) {
            return;
        }
        state = State.CLOSED;
        if (ackTask != null) ackTask.cancel(false);
        ackTask = null;
        ackCount = 0;
        receivedDatagrams.clear();
        receivedReliableFrames.clear();
        sentDatagrams.clear();
        pendingReliableFrames.clear();
        splitPackets.clear();
        orderedBuffers.forEach(Map::clear);
        releaseBytes(bufferedBytes);
        orderedCount = 0;
        bedrockSession.close();
        System.out.println("[RakNet] Session " + remoteAddress + " closed: " + reason);
    }

    private void detectMissingDatagrams(int sequence) {
        if (highestIncomingDatagram == -1) {
            if (sequence != 0) {
                sendNackRange(0, previousTriad(sequence));
            }
            highestIncomingDatagram = sequence;
            return;
        }

        if (!RakNetCodec.isNewerTriad(sequence, highestIncomingDatagram)) {
            return;
        }

        int nextExpected = RakNetCodec.incrementTriad(highestIncomingDatagram);
        if (sequence != nextExpected) {
            sendNackRange(nextExpected, previousTriad(sequence));
        }
        highestIncomingDatagram = sequence;
    }

    private RakNetFrame decodeFrame(ByteBuf buffer) {
        if (buffer.readableBytes() < 3) {
            throw new IllegalArgumentException("Truncated RakNet frame");
        }

        int flags = buffer.readUnsignedByte();
        RakNetReliability reliability = RakNetReliability.fromId((flags >>> 5) & 0x07);
        boolean split = (flags & 0x10) != 0;
        int bitLength = buffer.readUnsignedShort();
        int byteLength = (bitLength + 7) >>> 3;
        if (byteLength == 0 || byteLength > buffer.readableBytes()) {
            throw new IllegalArgumentException("Invalid RakNet frame length " + byteLength);
        }

        int reliableIndex = -1;
        int sequenceIndex = -1;
        int orderIndex = -1;
        int orderChannel = 0;

        if (reliability.reliable()) {
            requireReadable(buffer, 3);
            reliableIndex = RakNetCodec.readUnsignedTriadLE(buffer);
        }
        if (reliability.sequenced()) {
            requireReadable(buffer, 3);
            sequenceIndex = RakNetCodec.readUnsignedTriadLE(buffer);
        }
        if (reliability.hasOrdering()) {
            requireReadable(buffer, 4);
            orderIndex = RakNetCodec.readUnsignedTriadLE(buffer);
            orderChannel = buffer.readUnsignedByte();
            if (orderChannel >= MAX_ORDER_CHANNELS) {
                throw new IllegalArgumentException("RakNet order channel out of bounds: " + orderChannel);
            }
        }

        int splitCount = 0;
        int splitId = 0;
        int splitIndex = 0;
        if (split) {
            requireReadable(buffer, 10);
            long count = buffer.readUnsignedInt();
            splitId = buffer.readUnsignedShort();
            long index = buffer.readUnsignedInt();
            if (count < 2 || count > MAX_INCOMING_PARTS || index >= count) {
                throw new IllegalArgumentException("Invalid RakNet split metadata: count=" + count + ", index=" + index);
            }
            splitCount = (int) count;
            splitIndex = (int) index;
        }

        requireReadable(buffer, byteLength);
        byte[] payload = new byte[byteLength];
        buffer.readBytes(payload);
        return new RakNetFrame(reliability, reliableIndex, sequenceIndex, orderIndex, orderChannel,
                split, splitCount, splitId, splitIndex, payload);
    }

    private void receiveFrame(RakNetFrame frame) {
        if (frame.reliability().reliable()) {
            if (receivedReliableFrames.putIfAbsent(frame.reliableIndex(), Boolean.TRUE) != null) {
                return;
            }
            trimHistory(receivedReliableFrames, MAX_RELIABLE_HISTORY);
        }

        RakNetFrame completeFrame = frame;
        if (frame.split()) {
            completeFrame = receiveSplit(frame);
            if (completeFrame == null) {
                return;
            }
        }

        if (completeFrame.reliability().hasOrdering()) {
            receiveOrderedOrSequenced(completeFrame);
        } else {
            dispatchPayload(completeFrame.payload());
        }
    }

    private RakNetFrame receiveSplit(RakNetFrame frame) {
        SplitAccumulator accumulator = splitPackets.get(frame.splitId());
        if (accumulator == null) {
            if (splitPackets.size() >= 64) throw new IllegalArgumentException("Too many partial messages");
            reserveBytes(SplitAccumulator.overhead(frame.splitCount()) + frame.payload().length);
            accumulator = new SplitAccumulator(frame);
            splitPackets.put(frame.splitId(), accumulator);
        } else if (accumulator.splitCount != frame.splitCount() || accumulator.orderChannel != frame.orderChannel()
                || accumulator.orderIndex != frame.orderIndex() || accumulator.sequenceIndex != frame.sequenceIndex()
                || accumulator.reliability != frame.reliability()) {
            throw new IllegalArgumentException("Inconsistent RakNet fragments");
        } else {
            if (accumulator.parts[frame.splitIndex()] != null) return null;
            reserveBytes(frame.payload().length);
        }
        accumulator.add(frame.splitIndex(), frame.payload());
        if (!accumulator.complete()) {
            return null;
        }
        policy.reserveIncoming(accumulator.totalBytes);
        splitPackets.remove(frame.splitId());
        try {
            return accumulator.reassemble(frame);
        } finally {
            policy.releaseIncoming(accumulator.totalBytes);
            releaseBytes(accumulator.reservedBytes());
        }
    }

    private void receiveOrderedOrSequenced(RakNetFrame frame) {
        int channel = frame.orderChannel();
        int expected = expectedOrderIndex[channel];

        if (frame.orderIndex() == expected) {
            if (frame.reliability().sequenced()) {
                int latest = latestSequenceIndex[channel];
                if (latest == -1 || RakNetCodec.isNewerTriad(frame.sequenceIndex(), latest)) {
                    latestSequenceIndex[channel] = frame.sequenceIndex();
                    dispatchPayload(frame.payload());
                }
                return;
            }

            dispatchPayload(frame.payload());
            expectedOrderIndex[channel] = RakNetCodec.incrementTriad(expected);
            latestSequenceIndex[channel] = -1;
            flushOrderedChannel(channel);
            return;
        }

        if (!RakNetCodec.isNewerTriad(frame.orderIndex(), expected)) {
            return;
        }

        Map<Integer, List<RakNetFrame>> buffer = orderedBuffers.get(channel);
        if (orderedCount >= 4096) {
            throw new IllegalArgumentException("RakNet ordered-frame buffer overflow");
        }
        reserveBytes(ORDERED_OVERHEAD + frame.payload().length);
        orderedCount++;
        buffer.computeIfAbsent(frame.orderIndex(), ignored -> new ArrayList<>()).add(frame);
    }

    private void reserveBytes(int length) {
        if (length > MAX_BUFFERED_BYTES - bufferedBytes)
            throw new IllegalArgumentException("RakNet incoming buffer limit");
        policy.reserveIncoming(length);
        bufferedBytes += length;
    }

    private void releaseBytes(int length) {
        policy.releaseIncoming(length);
        bufferedBytes -= length;
    }

    private void flushOrderedChannel(int channel) {
        Map<Integer, List<RakNetFrame>> buffer = orderedBuffers.get(channel);
        while (true) {
            int expected = expectedOrderIndex[channel];
            List<RakNetFrame> frames = buffer.remove(expected);
            if (frames == null || frames.isEmpty()) {
                return;
            }

            orderedCount -= frames.size();
            for (var frame : frames) releaseBytes(ORDERED_OVERHEAD + frame.payload().length);
            RakNetFrame ordered = null;
            RakNetFrame newestSequenced = null;
            for (RakNetFrame candidate : frames) {
                if (candidate.reliability().sequenced()) {
                    if (newestSequenced == null ||
                            RakNetCodec.isNewerTriad(candidate.sequenceIndex(), newestSequenced.sequenceIndex())) {
                        newestSequenced = candidate;
                    }
                } else if (ordered == null) {
                    ordered = candidate;
                }
            }

            if (newestSequenced != null) {
                latestSequenceIndex[channel] = newestSequenced.sequenceIndex();
                dispatchPayload(newestSequenced.payload());
            }
            if (ordered == null) {
                return;
            }

            dispatchPayload(ordered.payload());
            expectedOrderIndex[channel] = RakNetCodec.incrementTriad(expected);
            latestSequenceIndex[channel] = -1;
        }
    }

    private void dispatchPayload(byte[] payload) {
        if (payload.length == 0) {
            return;
        }

        int packetId = payload[0] & 0xFF;
        switch (packetId) {
            case 0x00 -> handleConnectedPing(payload);
            case 0x03 -> {   }
            case 0x04 -> {   }
            case 0x09 -> handleConnectionRequest(payload);
            case 0x13 -> handleNewIncomingConnection(payload);
            case 0x15 -> close("client disconnect");
            case BedrockProtocol.RAKNET_FRAME_ID -> {
                if (state == State.CONNECTED && payload.length > 1) {
                    TimingsProfiler.time("Bedrock",
                            () -> bedrockSession.handleBatch(Arrays.copyOfRange(payload, 1, payload.length)));
                }
            }
            default -> { }
        }
    }

    private void handleConnectedPing(byte[] payload) {
        if (payload.length < 9) {
            return;
        }
        ByteBuf input = Unpooled.wrappedBuffer(payload);
        input.readByte();
        long pingTime = input.readLong();

        ByteBuf output = Unpooled.buffer(17);
        output.writeByte(0x03);
        output.writeLong(pingTime);
        output.writeLong(RakNetInfo.timeMillis());
        sendUnreliable(toByteArray(output));
    }

    private void handleConnectionRequest(byte[] payload) {
        if (payload.length < 18 || state == State.CLOSED || state == State.CONNECTED) {
            return;
        }

        ByteBuf input = Unpooled.wrappedBuffer(payload);
        input.readByte();
        long requestGuid = input.readLong();
        long requestTime = input.readLong();
        boolean security = input.readBoolean();
        if (security) {
            close("unsupported RakNet security");
            return;
        }
        if (clientGuid != 0 && requestGuid != clientGuid) {
            System.out.println("[RakNet] Client GUID changed during handshake for " + remoteAddress);
        }

        ByteBuf output = Unpooled.buffer(128);
        output.writeByte(0x10);
        RakNetCodec.writeAddress(output, remoteAddress);
        output.writeShort(0);

        InetSocketAddress zero = new InetSocketAddress("0.0.0.0", 0);
        for (int i = 0; i < 20; i++) {
            RakNetCodec.writeAddress(output, zero);
        }
        output.writeLong(requestTime);
        output.writeLong(RakNetInfo.timeMillis());
        state = State.REQUEST_ACCEPTED;
        sendReliableOrdered(toByteArray(output));
        System.out.println("[RakNet] ConnectionRequestAccepted -> " + remoteAddress);
    }

    private void handleNewIncomingConnection(byte[] payload) {
        if (state != State.REQUEST_ACCEPTED) {
            return;
        }
        state = State.CONNECTED;
        System.out.println("[RakNet] Session connected: " + remoteAddress + " mtu=" + mtu);
    }

    private void send(byte[] payload, RakNetReliability reliability, int orderChannel) {
        if (state == State.CLOSED) {
            return;
        }
        if (orderChannel < 0 || orderChannel >= MAX_ORDER_CHANNELS) {
            throw new IllegalArgumentException("Invalid RakNet order channel " + orderChannel);
        }

        int maxDatagramBytes = Math.max(256, mtu - RakNetConstants.IPV4_UDP_HEADER_SIZE);
        int unsplitHeader = frameHeaderSize(reliability, false);
        int splitHeader = frameHeaderSize(reliability, true);
        int maxUnsplitPayload = maxDatagramBytes - 4 - unsplitHeader;

        int orderIndex = reliability.hasOrdering() ? outgoingOrderIndex[orderChannel] : -1;
        int sequenceIndex = reliability.sequenced() ? outgoingSequenceIndex[orderChannel] : -1;
        if (reliability.ordered()) {
            outgoingOrderIndex[orderChannel] = RakNetCodec.incrementTriad(outgoingOrderIndex[orderChannel]);
            outgoingSequenceIndex[orderChannel] = 0;
        } else if (reliability.sequenced()) {
            outgoingSequenceIndex[orderChannel] = RakNetCodec.incrementTriad(outgoingSequenceIndex[orderChannel]);
        }

        if (payload.length <= maxUnsplitPayload) {
            int reliableIndex = reliability.reliable() ? nextReliableIndex() : -1;
            RakNetFrame frame = new RakNetFrame(reliability, reliableIndex, sequenceIndex, orderIndex,
                    orderChannel, false, 0, 0, 0, payload);
            sendFrame(frame);
            return;
        }

        int maxSplitPayload = maxDatagramBytes - 4 - splitHeader;
        if (maxSplitPayload <= 0) {
            throw new IllegalStateException("Negotiated MTU is too small for RakNet split frames");
        }

        int splitCount = (payload.length + maxSplitPayload - 1) / maxSplitPayload;
        if (splitCount > MAX_SPLIT_COUNT) {
            throw new IllegalArgumentException("Payload requires too many RakNet split frames: " + splitCount);
        }
        int splitId = outgoingSplitId++ & 0xFFFF;
        for (int splitIndex = 0; splitIndex < splitCount; splitIndex++) {
            int start = splitIndex * maxSplitPayload;
            int end = Math.min(payload.length, start + maxSplitPayload);
            byte[] part = Arrays.copyOfRange(payload, start, end);
            int reliableIndex = reliability.reliable() ? nextReliableIndex() : -1;
            RakNetFrame frame = new RakNetFrame(reliability, reliableIndex, sequenceIndex, orderIndex,
                    orderChannel, true, splitCount, splitId, splitIndex, part);
            sendFrame(frame);
        }
    }

    private void sendFrame(RakNetFrame frame) {
        if (frame.reliability().reliable() && sentDatagrams.size() >= MAX_IN_FLIGHT_RELIABLE_DATAGRAMS) {
            if (pendingReliableFrames.size() >= MAX_PENDING_RELIABLE_FRAMES) {
                close("reliable send queue overflow");
                return;
            }
            pendingReliableFrames.addLast(frame);
            return;
        }
        sendFrameNow(frame);
    }

    private void sendFrameNow(RakNetFrame frame) {
        byte[] payload = frame.payload();
        ByteBuf datagram = Unpooled.buffer(64 + payload.length);
        datagram.writeByte(0x80);
        int datagramSequence = outgoingDatagramSequence;
        outgoingDatagramSequence = RakNetCodec.incrementTriad(outgoingDatagramSequence);
        RakNetCodec.writeUnsignedTriadLE(datagram, datagramSequence);
        encodeFrame(datagram, frame);

        byte[] bytes = toByteArray(datagram);
        long now = System.currentTimeMillis();
        sendRaw(bytes);
        if (frame.reliability().reliable()) {
            sentDatagrams.put(datagramSequence,
                    new SentDatagram(datagramSequence, bytes, now, now, 1));
        }
    }

    private void flushPendingReliableFrames() {
        while (!pendingReliableFrames.isEmpty() && sentDatagrams.size() < MAX_IN_FLIGHT_RELIABLE_DATAGRAMS) {
            sendFrameNow(pendingReliableFrames.removeFirst());
        }
    }

    private void encodeFrame(ByteBuf buffer, RakNetFrame frame) {
        byte[] payload = frame.payload();
        int flags = frame.reliability().id() << 5;
        if (frame.split()) {
            flags |= 0x10;
        }
        buffer.writeByte(flags);
        int bitLength = Math.multiplyExact(payload.length, 8);
        if (bitLength > 0xFFFF) {
            throw new IllegalArgumentException("RakNet frame payload is too large");
        }
        buffer.writeShort(bitLength);

        if (frame.reliability().reliable()) {
            RakNetCodec.writeUnsignedTriadLE(buffer, frame.reliableIndex());
        }
        if (frame.reliability().sequenced()) {
            RakNetCodec.writeUnsignedTriadLE(buffer, frame.sequenceIndex());
        }
        if (frame.reliability().hasOrdering()) {
            RakNetCodec.writeUnsignedTriadLE(buffer, frame.orderIndex());
            buffer.writeByte(frame.orderChannel());
        }
        if (frame.split()) {
            buffer.writeInt(frame.splitCount());
            buffer.writeShort(frame.splitId());
            buffer.writeInt(frame.splitIndex());
        }
        buffer.writeBytes(payload);
    }

    private void queueAck(int sequence) {
        pendingAcks[ackCount++] = sequence;
        if (ackCount == pendingAcks.length) {
            if (ackTask != null) ackTask.cancel(false);
            flushAcks();
        } else if (ackTask == null) {
            ackTask = context.executor().schedule(this::flushAcks, ACK_DELAY_MILLIS, TimeUnit.MILLISECONDS);
        }
    }

    private void flushAcks() {
        ackTask = null;
        int count = ackCount;
        ackCount = 0;
        if (count == 0 || isClosed()) return;
        Arrays.sort(pendingAcks, 0, count);
        ByteBuf output = context.alloc().ioBuffer(3 + count * 4);
        output.writeByte(0xC0);
        output.writeShort(0);
        int records = 0;
        for (int i = 0; i < count;) {
            int start = pendingAcks[i++];
            int end = start;
            while (i < count && pendingAcks[i] <= end + 1) end = pendingAcks[i++];
            output.writeBoolean(start == end);
            RakNetCodec.writeUnsignedTriadLE(output, start);
            if (start != end) RakNetCodec.writeUnsignedTriadLE(output, end);
            records++;
        }
        output.setShort(1, records);
        context.writeAndFlush(new DatagramPacket(output, remoteAddress));
    }

    private void sendNackRange(int start, int end) {
        ByteBuf output = Unpooled.buffer(16);
        output.writeByte(0xA0);
        if (start <= end) {
            output.writeShort(1);
            output.writeByte(0);
            RakNetCodec.writeUnsignedTriadLE(output, start);
            RakNetCodec.writeUnsignedTriadLE(output, end);
        } else {
            output.writeShort(2);
            output.writeByte(0);
            RakNetCodec.writeUnsignedTriadLE(output, start);
            RakNetCodec.writeUnsignedTriadLE(output, 0xFFFFFF);
            output.writeByte(0);
            RakNetCodec.writeUnsignedTriadLE(output, 0);
            RakNetCodec.writeUnsignedTriadLE(output, end);
        }
        sendRaw(toByteArray(output));
    }

    private void onAcknowledgedSequence(int sequence, boolean negative) {
        SentDatagram sent = sentDatagrams.get(sequence);
        if (sent == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (!negative) {
            sentDatagrams.remove(sequence);
            if (sent.attempts == 1) {
                updateRoundTripTime(Math.max(1L, now - sent.firstSendMillis));
            }
            flushPendingReliableFrames();
            return;
        }
        retransmit(sent, now);
    }

    private void updateRoundTripTime(long sampleMillis) {
        if (smoothedRttMillis < 0.0) {
            smoothedRttMillis = sampleMillis;
            rttVarianceMillis = sampleMillis / 2.0;
        } else {
            rttVarianceMillis = 0.75 * rttVarianceMillis +
                    0.25 * Math.abs(smoothedRttMillis - sampleMillis);
            smoothedRttMillis = 0.875 * smoothedRttMillis + 0.125 * sampleMillis;
        }

        long candidate = Math.round(smoothedRttMillis + Math.max(100.0, 4.0 * rttVarianceMillis));
        retransmitTimeoutMillis = Math.max(MIN_RETRANSMIT_TIMEOUT_MILLIS,
                Math.min(candidate, MAX_RETRANSMIT_TIMEOUT_MILLIS));
    }

    private void retransmit(SentDatagram sent, long nowMillis) {
        if (sent.attempts >= RakNetConstants.MAX_RETRANSMIT_ATTEMPTS) {
            return;
        }
        sent.attempts++;
        retransmissions++;
        sent.lastSendMillis = nowMillis;
        sendRaw(sent.bytes);
    }

    private void sendRaw(byte[] bytes) {
        context.writeAndFlush(new DatagramPacket(Unpooled.wrappedBuffer(bytes), remoteAddress));
    }

    private int nextReliableIndex() {
        int result = outgoingReliableIndex;
        outgoingReliableIndex = RakNetCodec.incrementTriad(outgoingReliableIndex);
        return result;
    }

    private static int frameHeaderSize(RakNetReliability reliability, boolean split) {
        int size = 3;
        if (reliability.reliable()) {
            size += 3;
        }
        if (reliability.sequenced()) {
            size += 3;
        }
        if (reliability.hasOrdering()) {
            size += 4;
        }
        if (split) {
            size += 10;
        }
        return size;
    }

    private static int previousTriad(int value) {
        return (value - 1) & 0xFFFFFF;
    }

    private static void requireReadable(ByteBuf buffer, int bytes) {
        if (buffer.readableBytes() < bytes) {
            throw new IllegalArgumentException("Truncated RakNet frame");
        }
    }

    private static byte[] toByteArray(ByteBuf buffer) {
        byte[] bytes = new byte[buffer.readableBytes()];
        buffer.getBytes(buffer.readerIndex(), bytes);
        return bytes;
    }

    private static void trimHistory(LinkedHashMap<Integer, Boolean> map, int maxSize) {
        while (map.size() > maxSize) {
            Integer oldest = map.keySet().iterator().next();
            map.remove(oldest);
        }
    }

    private static final class SentDatagram {
        private final int sequence;
        private final byte[] bytes;
        private final long firstSendMillis;
        private long lastSendMillis;
        private int attempts;

        private SentDatagram(int sequence, byte[] bytes, long firstSendMillis, long lastSendMillis, int attempts) {
            this.sequence = sequence;
            this.bytes = bytes;
            this.firstSendMillis = firstSendMillis;
            this.lastSendMillis = lastSendMillis;
            this.attempts = attempts;
        }

        @Override
        public String toString() {
            return "SentDatagram{" + sequence + ", attempts=" + attempts + '}';
        }
    }

    private static final class SplitAccumulator {
        private final int splitCount;
        private final byte[][] parts;
        private final long createdAtMillis = System.currentTimeMillis();
        private final RakNetReliability reliability;
        private final int sequenceIndex;
        private final int orderIndex;
        private final int orderChannel;
        private int received;
        private int totalBytes;

        private SplitAccumulator(RakNetFrame first) {
            this.splitCount = first.splitCount();
            this.parts = new byte[splitCount][];
            this.reliability = first.reliability();
            this.sequenceIndex = first.sequenceIndex();
            this.orderIndex = first.orderIndex();
            this.orderChannel = first.orderChannel();
        }

        private static int overhead(int count) {
            return 256 + 40 * count;
        }

        private int reservedBytes() {
            return overhead(splitCount) + totalBytes;
        }

        private void add(int index, byte[] payload) {
            if (parts[index] != null) {
                return;
            }
            if (totalBytes + payload.length > MAX_REASSEMBLED_BYTES) {
                throw new IllegalArgumentException("RakNet split packet exceeds reassembly limit");
            }
            parts[index] = payload;
            totalBytes += payload.length;
            received++;
        }

        private boolean complete() {
            return received == splitCount;
        }

        private RakNetFrame reassemble(RakNetFrame finalFragment) {
            byte[] payload = new byte[totalBytes];
            int offset = 0;
            for (byte[] part : parts) {
                if (part == null) {
                    throw new IllegalStateException("Split packet marked complete with a missing fragment");
                }
                System.arraycopy(part, 0, payload, offset, part.length);
                offset += part.length;
            }
            return new RakNetFrame(reliability, finalFragment.reliableIndex(), sequenceIndex, orderIndex,
                    orderChannel, false, 0, 0, 0, payload);
        }
    }
}
