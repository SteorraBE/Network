package com.jaiden.steorra.core.network.nethernet;

import com.jaiden.steorra.core.network.NetworkPolicy;
import com.jaiden.steorra.core.network.bedrock.BedrockSession;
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
import java.util.concurrent.TimeUnit;

final class NetherNetSession extends SimpleChannelInboundHandler<ByteBuf> implements BedrockTransport {
    private static final int MAX_BATCH_SIZE = 8 * 1024 * 1024;

    private final NetherNetChannel channel;
    private final BedrockSession session = new BedrockSession(this);

    NetherNetSession(NetherNetChannel channel) {
        this.channel = channel;
    }

    @Override
    public void channelActive(ChannelHandlerContext context) {
        if (!NetworkPolicy.current().allow(remoteAddress().getAddress(), false, true, System.nanoTime())) {
            close("connection limit");
            return;
        }
        var timeout = context.executor().scheduleAtFixedRate(session::checkLogin, 1, 1, TimeUnit.SECONDS);
        channel.closeFuture().addListener(future -> timeout.cancel(false));
        context.fireChannelActive();
    }

    @Override
    protected void channelRead0(ChannelHandlerContext context, ByteBuf batch) {
        if (!batch.isReadable() || batch.readableBytes() > MAX_BATCH_SIZE) {
            close("invalid Bedrock batch length");
            return;
        }
        session.handleBatch(ByteBufUtil.getBytes(batch));
    }

    @Override
    public void channelInactive(ChannelHandlerContext context) {
        try {
            session.close();
        } finally {
            context.fireChannelInactive();
        }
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
    public void execute(Runnable task) {
        if (channel.isOpen()) channel.eventLoop().execute(task);
    }

    @Override
    public boolean isClosed() {
        return !channel.isActive();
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
    public boolean canSendChunks() {
        return channel.isWritable();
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
