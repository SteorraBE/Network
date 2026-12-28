package com.jaiden.steorra.core.network.nethernet;

import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.channel.nio.NioIoHandler;
import io.netty.util.concurrent.DefaultThreadFactory;
import org.cloudburstmc.netty.channel.nethernet.NetherNetChannel;
import org.cloudburstmc.netty.channel.nethernet.NetherNetChannelFactory;
import org.cloudburstmc.netty.channel.nethernet.config.NetherChannelOption;
import org.cloudburstmc.netty.channel.nethernet.signaling.NetherNetHTTPServerSignaling;
import org.cloudburstmc.netty.channel.nethernet.signaling.PongData;
import org.cloudburstmc.netty.util.nethernet.OperatorIdentity;
import org.cloudburstmc.netty.util.nethernet.TokenTrust;
import tel.schich.libdatachannel.LibDataChannelArchDetect;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.IntSupplier;

public final class NetherNetServer implements AutoCloseable {
    private final EventLoopGroup group;
    private final Channel channel;

    public NetherNetServer(int signalingPort, int webRtcPort, String advertisedAddress, Path identityFile,
                           String serverName, String worldName, int maxPlayers, IntSupplier onlinePlayers) throws Exception {
        this(new Prepared(identityFile), signalingPort, webRtcPort, advertisedAddress, serverName, worldName, maxPlayers, onlinePlayers);
    }

    public static final class Prepared {
        private final OperatorIdentity identity;

        public Prepared(Path identityFile) throws Exception {
            LibDataChannelArchDetect.initialize();
            Files.createDirectories(identityFile.toAbsolutePath().getParent());
            identity = OperatorIdentity.fromPemOrCreate(identityFile.toFile(), "Steorra");
        }
    }

    public NetherNetServer(Prepared prepared, int signalingPort, int webRtcPort, String advertisedAddress,
                           String serverName, String worldName, int maxPlayers, IntSupplier onlinePlayers) throws Exception {
        var builder = new NetherNetHTTPServerSignaling.Builder()
                .setIdentity(prepared.identity)
                .setTokenTrust(TokenTrust.MINECRAFT_AUTH)
                .setIceOnLocalPort(false)
                .setMotdProvider((host, remoteAddress, client) -> new PongData.Builder()
                        .setServerName(serverName)
                        .setLevelName(worldName)
                        .setProtocol(BedrockProtocol.PROTOCOL_VERSION)
                        .setVersion(BedrockProtocol.MINECRAFT_VERSION)
                        .setPlayerCount(onlinePlayers.getAsInt())
                        .setMaxPlayerCount(maxPlayers)
                        .setOnlineAuth(true)
                        .setSelfSignedAuth(false)
                        .build());
        if (!advertisedAddress.isBlank()) {
            builder.setAdvertisedAddresses(List.of(advertisedAddress));
        }
        NetherNetHTTPServerSignaling signaling = builder.build();

        group = new MultiThreadIoEventLoopGroup(2, new DefaultThreadFactory("Steorra-NetherNet"), NioIoHandler.newFactory());
        try {
            ChannelFuture binding = new ServerBootstrap()
                    .group(group)
                    .channelFactory(NetherNetChannelFactory.server(signaling))
                    .option(NetherChannelOption.NETHER_SERVER_ICE_ADDRESS, new InetSocketAddress(webRtcPort))
                    .childHandler(new ChannelInitializer<NetherNetChannel>() {
                        @Override
                        protected void initChannel(NetherNetChannel client) {
                            client.pipeline().addLast(new NetherNetSession(client));
                        }
                    })
                    .bind(new InetSocketAddress(signalingPort)).awaitUninterruptibly();
            if (!binding.isSuccess()) throw new IOException("Could not bind NetherNet", binding.cause());
            channel = binding.channel();
        } catch (Exception | LinkageError failure) {
            try {
                signaling.close();
            } finally {
                group.shutdownGracefully();
            }
            throw failure;
        }
    }

    @Override
    public void close() {
        try {
            channel.close().awaitUninterruptibly();
        } finally {
            group.shutdownGracefully().awaitUninterruptibly();
        }
    }
}
