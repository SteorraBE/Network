package com.jaiden.steorra.core.network;

import io.netty.bootstrap.Bootstrap;
import java.io.IOException;
import io.netty.channel.Channel;
import io.netty.channel.ChannelOption;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.channel.nio.NioIoHandler;
import io.netty.channel.socket.nio.NioDatagramChannel;
import java.util.concurrent.TimeUnit;

/** Owns a UDP listener and its event loop. Bind and close off the event loop. */
public final class RakNetServer implements AutoCloseable {
    private final MultiThreadIoEventLoopGroup group;
    private final Channel channel;

    public RakNetServer(int port, NetworkPolicy policy) throws InterruptedException, IOException {
        group = new MultiThreadIoEventLoopGroup(1, NioIoHandler.newFactory());
        try {
            var binding = new Bootstrap().group(group).channel(NioDatagramChannel.class)
                    .option(ChannelOption.SO_BROADCAST, true)
                    .handler(new RakNetPacketHandler(policy)).bind(port);
            binding.await();
            if (!binding.isSuccess()) throw new IOException("Could not bind UDP port " + port, binding.cause());
            channel = binding.channel();
        } catch (IOException | InterruptedException | RuntimeException | Error failure) {
            group.shutdownGracefully(0, 5, TimeUnit.SECONDS);
            throw failure;
        }
    }

    @Override public void close() {
        try {
            channel.close().syncUninterruptibly();
        } finally {
            group.shutdownGracefully(0, 5, TimeUnit.SECONDS).syncUninterruptibly();
        }
    }
}
