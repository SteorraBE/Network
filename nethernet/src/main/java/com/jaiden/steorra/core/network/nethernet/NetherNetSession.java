package com.jaiden.steorra.core.network.nethernet;

import com.jaiden.steorra.core.network.NetworkPolicy;
import com.jaiden.steorra.core.network.bedrock.ProtocolSession;
import com.jaiden.steorra.core.network.bedrock.BedrockTransport;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.SimpleChannelInboundHandler;
import org.cloudburstmc.netty.channel.nethernet.NetherNetChannel;
import org.cloudburstmc.netty.channel.nethernet.NetherNetChildChannel;
import org.cloudburstmc.netty.util.nethernet.TransportIdentityBinding;

import java.net.InetSocketAddress;
import java.security.PublicKey;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

final class NetherNetSession extends SimpleChannelInboundHandler<ByteBuf> implements BedrockTransport {
    private static final int MAX_BATCH_SIZE = 8 * 1024 * 1024;

    private final NetherNetChannel channel;
    private final NetworkPolicy policy;
    private final ProtocolSession session;
    private ScheduledFuture<?> activationDeadline;
    private ScheduledFuture<?> maintenance;
    private volatile boolean stopped;

    NetherNetSession(NetherNetChannel channel) {
        this(channel, new NetworkPolicy(java.util.Map.of()));
    }

    NetherNetSession(NetherNetChannel channel, NetworkPolicy policy) {
        this.channel = channel;
        this.policy = policy;
        this.session = policy.host().open(this, policy);
    }

    @Override
    public void handlerAdded(ChannelHandlerContext context) {
        if (!policy.attach(session)) {
            stop();
            context.close();
            return;
        }
        activationDeadline = context.executor().schedule(() -> {
            stop();
            context.close();
        }, 10, TimeUnit.SECONDS);
    }

    @Override
    public void channelActive(ChannelHandlerContext context) {
        if (stopped || maintenance != null) return;
        activationDeadline.cancel(false);
        if (!policy.allow(remoteAddress().getAddress(), false, true, System.nanoTime())) {
            stop();
            context.close();
            return;
        }
        maintenance = context.executor().scheduleAtFixedRate(session::checkConnection, 1, 1, TimeUnit.SECONDS);
        context.fireChannelActive();
    }

    @Override
    protected void channelRead0(ChannelHandlerContext context, ByteBuf batch) {
        if (stopped || maintenance == null) return;
        if (!batch.isReadable() || batch.readableBytes() > MAX_BATCH_SIZE) {
            close("invalid Bedrock batch length");
            return;
        }
        session.handleBatch(ByteBufUtil.getBytes(batch));
    }

    @Override
    public void channelInactive(ChannelHandlerContext context) {
        try {
            stop();
        } finally {
            context.fireChannelInactive();
        }
    }

    @Override
    public void handlerRemoved(ChannelHandlerContext context) {
        stop();
    }

    private void stop() {
        if (stopped) return;
        stopped = true;
        if (activationDeadline != null) activationDeadline.cancel(false);
        if (maintenance != null) maintenance.cancel(false);
        session.close();
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext context, Throwable cause) {
        String reason = cause.getClass().getSimpleName();
        String detail = cause.getMessage();
        if (detail != null) reason += ": " + detail.replaceAll("[\\p{Cc}\\p{Cf}]", " ");
        close(reason);
    }

    @Override
    public InetSocketAddress remoteAddress() {
        return channel.reportedAddress().address();
    }

    @Override
    public boolean scheduleNanos(Runnable task, long delay) {
        if (isClosed()) return false;
        channel.eventLoop().schedule(task, delay, TimeUnit.NANOSECONDS);
        return true;
    }

    @Override
    public void execute(Runnable task) {
        if (!stopped && channel.isOpen()) channel.eventLoop().execute(task);
    }

    @Override
    public void executePromptly(Runnable task) {
        if (stopped) return;
        if (channel.eventLoop().inEventLoop() && channel.isActive()) task.run();
        else execute(task);
    }

    @Override
    public boolean isClosed() {
        return stopped || !channel.isActive();
    }

    @Override
    public void close(String reason) {
        System.out.println("[NetherNet] Session " + remoteAddress() + " closed: " + reason);
        channel.close();
    }

    @Override
    public void sendBatch(byte[] batch) {
        channel.writeAndFlush(Unpooled.wrappedBuffer(batch)).addListener(ChannelFutureListener.CLOSE_ON_FAILURE);
    }

    @Override
    public int chunkStreamByteBudget() {
        var stats = channel.sctpStats();
        return stats == null ? 16 * 1024 : terrainBudget(stats.sendQueueBytes(), stats.congestionWindow());
    }

    static int terrainBudget(long queued, long window) {
        long limit = window > 0 ? Math.clamp(window / 2, 8192L, 32768L) : 16384L;
        return (int) Math.min(16384L, limit - Math.clamp(queued, 0L, limit));
    }

    @Override
    public String transportName() { return "NetherNet"; }

    @Override
    public String connectionMetrics() {
        var stats = channel.sctpStats();
        if (stats == null) return "NetherNet | RTT unavailable";
        long ms = stats.rtt().toMillis();
        return "NetherNet | RTT " + (ms > 0 ? ms + " ms" : "pending")
                + " | Send queue " + stats.sendQueueBytes() + " B | Timeouts " + stats.dataTimeouts();
    }

    @Override
    public boolean canSendChunks() {
        return !isClosed() && channel.isWritable();
    }

    @Override
    public boolean bindsLoginIdentity() {
        return true;
    }

    @Override
    public void bindLoginIdentity(PublicKey key) {
        if (!(channel instanceof NetherNetChildChannel)) {
            throw new IllegalArgumentException("Missing NetherNet client channel");
        }
        String mismatch = TransportIdentityBinding.mismatch(channel, key);
        if (mismatch != null) throw new IllegalArgumentException(mismatch);
    }
}
