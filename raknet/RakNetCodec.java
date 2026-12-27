package com.jaiden.steorra.core.network.raknet;

import io.netty.buffer.ByteBuf;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;

public final class RakNetCodec {
    private RakNetCodec() {}

    public static int readUnsignedTriadLE(ByteBuf buffer) {
        return buffer.readUnsignedByte()
                | (buffer.readUnsignedByte() << 8)
                | (buffer.readUnsignedByte() << 16);
    }

    public static void writeUnsignedTriadLE(ByteBuf buffer, int value) {
        int normalized = value & 0xFFFFFF;
        buffer.writeByte(normalized & 0xFF);
        buffer.writeByte((normalized >>> 8) & 0xFF);
        buffer.writeByte((normalized >>> 16) & 0xFF);
    }

    public static int incrementTriad(int value) {
        return (value + 1) & 0xFFFFFF;
    }

    public static boolean isNewerTriad(int value, int reference) {
        int diff = (value - reference) & 0xFFFFFF;
        return diff != 0 && diff < 0x800000;
    }

    public static void writeAddress(ByteBuf buffer, InetSocketAddress address) {
        InetAddress inetAddress = address.getAddress();
        if (inetAddress instanceof Inet4Address) {
            buffer.writeByte(4);
            byte[] bytes = inetAddress.getAddress();
            for (byte value : bytes) {
                buffer.writeByte((~value) & 0xFF);
            }
            buffer.writeShort(address.getPort());
            return;
        }

        if (inetAddress instanceof Inet6Address inet6Address) {
            buffer.writeByte(6);
            buffer.writeShortLE(23);
            buffer.writeShort(address.getPort());
            buffer.writeInt(0);
            buffer.writeBytes(inet6Address.getAddress());
            buffer.writeInt(inet6Address.getScopeId());
            return;
        }

        throw new IllegalArgumentException("Unsupported address: " + address);
    }

    public static InetSocketAddress readAddress(ByteBuf buffer) {
        int version = buffer.readUnsignedByte();
        try {
            if (version == 4) {
                byte[] bytes = new byte[4];
                for (int i = 0; i < bytes.length; i++) {
                    bytes[i] = (byte) ~buffer.readUnsignedByte();
                }
                int port = buffer.readUnsignedShort();
                return new InetSocketAddress(InetAddress.getByAddress(bytes), port);
            }

            if (version == 6) {
                buffer.readUnsignedShortLE();
                int port = buffer.readUnsignedShort();
                buffer.readInt();
                byte[] bytes = new byte[16];
                buffer.readBytes(bytes);
                int scope = buffer.readInt();
                Inet6Address address = Inet6Address.getByAddress(null, bytes, scope);
                return new InetSocketAddress(address, port);
            }
        } catch (UnknownHostException exception) {
            throw new IllegalArgumentException("Invalid RakNet address", exception);
        }

        throw new IllegalArgumentException("Unsupported RakNet address version " + version);
    }

    public static int addressSize(ByteBuf buffer) {
        int readerIndex = buffer.readerIndex();
        int version = buffer.getUnsignedByte(readerIndex);
        return switch (version) {
            case 4 -> 7;
            case 6 -> 29;
            default -> throw new IllegalArgumentException("Unsupported RakNet address version " + version);
        };
    }
}
