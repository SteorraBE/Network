package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockBinary;
import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import io.netty.buffer.ByteBuf;

import java.util.Base64;
import java.util.Map;
import java.util.UUID;

public record PlayerSkinPacket(UUID uuid, Skin skin) implements BedrockPacket {
    @Override public int packetId() { return BedrockProtocol.PLAYER_SKIN_PACKET; }

    public static final class Skin {
        final String id = UUID.randomUUID().toString();
        final int width, height;
        final boolean slim;
        private final byte[] pixels;

        private Skin(int width, int height, boolean slim, byte[] pixels) {
            this.width = width;
            this.height = height;
            this.slim = slim;
            this.pixels = pixels;
        }

        void writePixels(ByteBuf out) { BedrockBinary.writeByteArray(out, pixels); }

        private static Skin classic(int w, int h, boolean slim, byte[] data) {
            if (!(w == 64 && (h == 32 || h == 64) || w == 128 && h == 128) || data.length != w * h * 4)
                return null;
            int solid = 0;
            for (int i = 3; i < data.length; i += 4) if ((data[i] & 255) >= 128) solid++;
            if (solid < w * h / 5) return null;
            return new Skin(w, h, slim && h != 32, data);
        }

        public static Skin login(Map<String, Object> data) {
            if (Boolean.TRUE.equals(data.get("PersonaSkin")) || !(data.get("SkinData") instanceof String image)
                    || image.length() > 87384 || !(data.get("SkinImageWidth") instanceof Number width)
                    || !(data.get("SkinImageHeight") instanceof Number height)) return null;
            try {
                return classic(width.intValue(), height.intValue(), "slim".equals(data.get("ArmSize")),
                        Base64.getDecoder().decode(image));
            } catch (IllegalArgumentException badImage) {
                return null;
            }
        }
    }

    private static int count(ByteBuf in, int max) {
        int size = BedrockBinary.readUnsignedVarInt(in);
        if (size < 0 || size > max) throw new IllegalArgumentException("Skin field limit");
        return size;
    }

    private static void skip(ByteBuf in, int limit) { in.skipBytes(count(in, limit)); }

    static PlayerSkinPacket read(ByteBuf in) {
        if (in.readableBytes() > 1024 * 1024) throw new IllegalArgumentException("Skin size limit");
        UUID player = BedrockBinary.readUuid(in);
        skip(in, 1024);
        skip(in, 16384);
        int w = in.readIntLE(), h = in.readIntLE();
        byte[] image = BedrockBinary.readByteArray(in, 262144);
        int animations = count(in, 32);
        for (int i = 0; i < animations; i++) {
            in.skipBytes(8);
            skip(in, 524288);
            BedrockBinary.readUnsignedVarInt(in);
            in.skipBytes(4);
            BedrockBinary.readUnsignedVarInt(in);
        }
        in.skipBytes(8);
        skip(in, 65536);
        skip(in, 524288);
        skip(in, 256);
        skip(in, 131072);
        skip(in, 1024);
        skip(in, 2048);
        int arms = in.readUnsignedByte();
        in.skipBytes(4);
        int pieces = count(in, 128);
        for (int i = 0; i < pieces; i++) {
            skip(in, 1024);
            in.skipBytes(21);
            skip(in, 1024);
        }
        int colors = count(in, 128);
        for (int i = 0; i < colors; i++) {
            skip(in, 256);
            in.skipBytes(16);
        }
        boolean persona = false;
        for (int i = 0; i < 5; i++) {
            int flag = in.readUnsignedByte();
            if (flag > 1) throw new IllegalArgumentException("Invalid skin flag");
            if (i == 1) persona = flag == 1;
        }
        skip(in, 64);
        skip(in, 1024);
        skip(in, 1024);
        skip(in, 1024);
        if (in.isReadable() || arms > 1) throw new IllegalArgumentException("Invalid skin packet");
        return new PlayerSkinPacket(player, persona || pieces != 0 ? null : Skin.classic(w, h, arms == 0, image));
    }
}
