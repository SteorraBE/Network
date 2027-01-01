package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockBinary;
import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

import java.math.BigInteger;

public record ClientMovementPredictionSyncPacket(
        BigInteger actorFlags, float scale, float width, float height,
        float movementSpeed, float underwaterSpeed, float lavaSpeed, float jumpStrength,
        float health, float hunger, float friction, float bounciness, float airDrag,
        long entityUniqueId, boolean flying) implements BedrockPacket {
    private static final int MAX_FLAG_BITS = 3 * Long.SIZE;

    @Override
    public int packetId() {
        return BedrockProtocol.CLIENT_MOVEMENT_PREDICTION_SYNC_PACKET;
    }

    static ClientMovementPredictionSyncPacket decode(ByteBuf input) {
        BigInteger flags = BigInteger.ZERO;
        for (int shift = 0; ; shift += 7) {
            if (shift >= MAX_FLAG_BITS || input.readableBytes() < 51)
                throw new IllegalArgumentException("Invalid movement prediction flags or length");
            int value = input.readUnsignedByte();
            flags = flags.or(BigInteger.valueOf(value & 127).shiftLeft(shift));
            if ((value & 128) == 0) break;
        }
        if (flags.bitLength() > MAX_FLAG_BITS) throw new IllegalArgumentException("Movement prediction flag overflow");
        return new ClientMovementPredictionSyncPacket(flags, number(input), number(input), number(input),
                number(input), number(input), number(input), number(input), number(input), number(input),
                number(input), number(input), number(input), BedrockBinary.readVarLong(input), flying(input));
    }

    private static float number(ByteBuf input) {
        float value = input.readFloatLE();
        if (!Float.isFinite(value)) throw new IllegalArgumentException("Non-finite movement prediction");
        return value;
    }

    private static boolean flying(ByteBuf input) {
        if (input.readableBytes() != 1 || input.getUnsignedByte(input.readerIndex()) > 1)
            throw new IllegalArgumentException("Invalid movement prediction flight state");
        return input.readBoolean();
    }

    ByteBuf encode() {
        if (actorFlags.signum() < 0 || actorFlags.bitLength() > MAX_FLAG_BITS)
            throw new IllegalArgumentException("Invalid movement prediction flags");
        ByteBuf out = Unpooled.buffer(64);
        BigInteger flags = actorFlags;
        while (flags.bitLength() > 7) {
            out.writeByte((flags.intValue() & 127) | 128);
            flags = flags.shiftRight(7);
        }
        out.writeByte(flags.intValue()).writeFloatLE(scale).writeFloatLE(width).writeFloatLE(height)
                .writeFloatLE(movementSpeed).writeFloatLE(underwaterSpeed).writeFloatLE(lavaSpeed)
                .writeFloatLE(jumpStrength).writeFloatLE(health).writeFloatLE(hunger)
                .writeFloatLE(friction).writeFloatLE(bounciness).writeFloatLE(airDrag);
        BedrockBinary.writeVarLong(out, entityUniqueId);
        return out.writeBoolean(flying);
    }
}
