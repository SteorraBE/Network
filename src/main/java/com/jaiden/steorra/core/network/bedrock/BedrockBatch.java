package com.jaiden.steorra.core.network.bedrock;

import com.jaiden.steorra.core.network.bedrock.packet.BedrockPacket;
import com.jaiden.steorra.core.network.bedrock.packet.BedrockPacketCodec;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public final class BedrockBatch {
    private BedrockBatch() {}

    public static byte[] encode(BedrockPacket packet, boolean compressed) {
        ByteBuf payload = BedrockPacketCodec.encode(packet);
        byte[] batchBytes;
        try {
            int id = packet.packetId();
            int length = varIntSize(id) + payload.readableBytes();
            batchBytes = new byte[varIntSize(length) + length];
            ByteBuf batch = Unpooled.wrappedBuffer(batchBytes).clear();
            try {
                BedrockBinary.writeUnsignedVarInt(batch, length);
                BedrockBinary.writeUnsignedVarInt(batch, id);
                batch.writeBytes(payload);
            } finally {
                batch.release();
            }
        } finally {
            payload.release();
        }
        if (!compressed) return batchBytes;
        return compress(batchBytes);
    }

    public static final int GROUP_LIMIT = 16;

    public static byte[] encodeGroup(java.util.List<BedrockPacket> packets) {
        if (packets.isEmpty() || packets.size() > GROUP_LIMIT) throw new IllegalArgumentException("Invalid group size");
        if (packets.size() == 1) return encode(packets.getFirst(), true);
        ByteBuf batch = Unpooled.buffer(packets.size() * 48);
        try {
            for (var packet : packets) {
                ByteBuf payload = BedrockPacketCodec.encode(packet);
                try {
                    int id = packet.packetId();
                    BedrockBinary.writeUnsignedVarInt(batch, varIntSize(id) + payload.readableBytes());
                    BedrockBinary.writeUnsignedVarInt(batch, id);
                    batch.writeBytes(payload);
                } finally {
                    payload.release();
                }
            }
            return compress(io.netty.buffer.ByteBufUtil.getBytes(batch));
        } finally {
            batch.release();
        }
    }

    private static byte[] compress(byte[] batchBytes) {
        boolean deflate = batchBytes.length >= BedrockProtocol.COMPRESSION_THRESHOLD;
        byte[] body = deflate ? BedrockCompression.compressZlib(batchBytes) : batchBytes;
        if (deflate && body.length >= batchBytes.length) {
            deflate = false;
            body = batchBytes;
        }
        byte[] result = new byte[1 + body.length];
        result[0] = (byte) (deflate ? BedrockProtocol.COMPRESSION_HEADER_ZLIB : BedrockProtocol.COMPRESSION_HEADER_NONE);
        System.arraycopy(body, 0, result, 1, body.length);
        return result;
    }

    private static int varIntSize(int value) {
        int bits = Integer.SIZE - Integer.numberOfLeadingZeros(value);
        return Math.max(1, (bits + 6) / 7);
    }
}
