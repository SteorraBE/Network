package com.jaiden.steorra.core.network.bedrock;

import io.netty.buffer.ByteBuf;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

public final class BedrockBinary {
    private BedrockBinary() {}

    public static int readUnsignedVarInt(ByteBuf buffer) {
        int value = 0;
        for (int position = 0; position < 35; position += 7) {
            if (!buffer.isReadable()) {
                throw new IllegalArgumentException("Truncated unsigned VarInt");
            }
            int current = buffer.readUnsignedByte();
            if (position == 28 && (current & 0xF0) != 0) throw new IllegalArgumentException("VarInt overflow");
            value |= (current & 0x7F) << position;
            if ((current & 0x80) == 0) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unsigned VarInt is too large");
    }

    public static int readVarInt(ByteBuf buffer) {
        int raw = readUnsignedVarInt(buffer);
        return (raw >>> 1) ^ -(raw & 1);
    }

    public static void writeUnsignedVarInt(ByteBuf buffer, int value) {
        long unsigned = Integer.toUnsignedLong(value);
        do {
            int current = (int) (unsigned & 0x7F);
            unsigned >>>= 7;
            if (unsigned != 0) {
                current |= 0x80;
            }
            buffer.writeByte(current);
        } while (unsigned != 0);
    }

    public static void writeVarInt(ByteBuf buffer, int value) {
        writeUnsignedVarInt(buffer, (value << 1) ^ (value >> 31));
    }

    public static long readUnsignedVarLong(ByteBuf buffer) {
        long value = 0;
        for (int position = 0; position < 70; position += 7) {
            if (!buffer.isReadable()) {
                throw new IllegalArgumentException("Truncated unsigned VarLong");
            }
            int current = buffer.readUnsignedByte();
            if (position == 63 && (current & 0xFE) != 0) throw new IllegalArgumentException("VarLong overflow");
            value |= (long) (current & 0x7F) << position;
            if ((current & 0x80) == 0) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unsigned VarLong is too large");
    }

    public static long readVarLong(ByteBuf buffer) {
        long raw = readUnsignedVarLong(buffer);
        return (raw >>> 1) ^ -(raw & 1L);
    }

    public static void writeUnsignedVarLong(ByteBuf buffer, long value) {
        long remaining = value;
        do {
            int current = (int) (remaining & 0x7F);
            remaining >>>= 7;
            if (remaining != 0) {
                current |= 0x80;
            }
            buffer.writeByte(current);
        } while (remaining != 0);
    }

    public static void writeVarLong(ByteBuf buffer, long value) {
        writeUnsignedVarLong(buffer, (value << 1) ^ (value >> 63));
    }

    public static byte[] readByteArray(ByteBuf buffer, int maxBytes) {
        int length = readUnsignedVarInt(buffer);
        if (length < 0 || length > maxBytes || length > buffer.readableBytes()) {
            throw new IllegalArgumentException("Invalid Bedrock byte-array length " + length);
        }
        byte[] result = new byte[length];
        buffer.readBytes(result);
        return result;
    }

    public static void writeByteArray(ByteBuf buffer, byte[] value) {
        writeUnsignedVarInt(buffer, value.length);
        buffer.writeBytes(value);
    }

    public static String readString(ByteBuf buffer, int maxBytes) {
        int length = readUnsignedVarInt(buffer);
        return readUtf8(buffer, length, maxBytes);
    }

    public static String readUtf8(ByteBuf buffer, int length, int maxBytes) {
        if (length < 0 || length > maxBytes || length > buffer.readableBytes()) {
            throw new IllegalArgumentException("Invalid Bedrock UTF-8 length " + length);
        }
        return buffer.readCharSequence(length, StandardCharsets.UTF_8).toString();
    }

    public static void writeString(ByteBuf buffer, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        writeUnsignedVarInt(buffer, bytes.length);
        buffer.writeBytes(bytes);
    }

    public static UUID readUuid(ByteBuf buffer) {
        if (buffer.readableBytes() < Long.BYTES * 2) {
            throw new IllegalArgumentException("Truncated Bedrock UUID");
        }
        long mostSignificantBits = buffer.readLongLE();
        long leastSignificantBits = buffer.readLongLE();
        return new UUID(mostSignificantBits, leastSignificantBits);
    }

    public static void writeUuid(ByteBuf buffer, UUID uuid) {
        buffer.writeLongLE(uuid.getMostSignificantBits());
        buffer.writeLongLE(uuid.getLeastSignificantBits());
    }

    public static BlockPosition readBlockPosition(ByteBuf buffer) {
        return new BlockPosition(readVarInt(buffer), readVarInt(buffer), readVarInt(buffer));
    }

    public static void writeBlockPosition(ByteBuf buffer, int x, int y, int z) {
        writeVarInt(buffer, x);
        writeVarInt(buffer, y);
        writeVarInt(buffer, z);
    }
    public record BlockPosition(int x, int y, int z) {}
}
