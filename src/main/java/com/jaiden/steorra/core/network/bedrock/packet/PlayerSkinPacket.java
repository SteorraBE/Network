package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockBinary;
import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import io.netty.buffer.ByteBuf;

import java.util.ArrayList;
import java.util.List;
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
        private final byte[] cape;
        final SkinPolicy.Appearance appearance;

        private Skin(int width, int height, boolean slim, byte[] pixels, byte[] cape, SkinPolicy.Appearance appearance) {
            this.width = width;
            this.height = height;
            this.slim = slim;
            this.pixels = pixels;
            this.cape = cape;
            this.appearance = appearance;
        }

        void writePixels(ByteBuf out) { BedrockBinary.writeByteArray(out, pixels); }

        void writeCape(ByteBuf out) {
            int size = cape.length == 8192 ? 64 : cape.length == 32768 ? 128 : 0;
            out.writeIntLE(size).writeIntLE(size / 2);
            BedrockBinary.writeByteArray(out, cape);
        }

        boolean hasCape() { return cape.length > 0; }

        private static Skin validated(int w, int h, boolean slim, byte[] data, int cw, int ch, byte[] cape,
                                      String patch, boolean persona, List<String> pieces, SkinPolicy policy) {
            if (!(w == 64 && (h == 32 || h == 64) || w == 128 && h == 128
                    || persona && w == 256 && h == 256) || data.length != w * h * 4)
                return null;
            slim = slim && h != 32;
            var appearance = policy.resolve(patch, persona, pieces, slim);
            if ((persona || !pieces.isEmpty()) && appearance.pieces().isEmpty()) return null;
            if (!(cw == 64 || cw == 128) || ch != cw / 2 || cape.length != cw * ch * 4) cape = new byte[0];
            int solid = 0;
            for (int i = 3; i < data.length; i += 4) if ((data[i] & 255) >= 128) solid++;
            if (solid < w * h / 5) return null;
            return new Skin(w, h, slim, data, cape, appearance);
        }

        private static byte[] decoded(Object value, int max) {
            if (!(value instanceof String text) || text.length() > max) return new byte[0];
            try {
                return Base64.getDecoder().decode(text);
            } catch (IllegalArgumentException invalid) {
                return new byte[0];
            }
        }

        private static int dimension(Object value) {
            return value instanceof Number n && n.doubleValue() == n.intValue() ? n.intValue() : 0;
        }

        public static Skin login(Map<String, Object> data) { return login(data, SkinPolicy.server); }

        static Skin login(Map<String, Object> data, SkinPolicy policy) {
            var pieces = new ArrayList<String>();
            if (data.get("PersonaPieces") instanceof List<?> list) {
                if (list.size() > 32) return null;
                for (Object element : list) {
                    if (!(element instanceof Map<?, ?> row) || !(row.get("PieceId") instanceof String id)
                            || id.length() > 128) return null;
                    pieces.add(id);
                }
            }
            String patch = new String(decoded(data.get("SkinResourcePatch"), 21848), java.nio.charset.StandardCharsets.UTF_8);
            return validated(dimension(data.get("SkinImageWidth")), dimension(data.get("SkinImageHeight")),
                    "slim".equals(data.get("ArmSize")), decoded(data.get("SkinData"), 349528),
                    dimension(data.get("CapeImageWidth")), dimension(data.get("CapeImageHeight")),
                    decoded(data.get("CapeData"), 43692), patch, Boolean.TRUE.equals(data.get("PersonaSkin")), pieces, policy);
        }
    }

    private static int count(ByteBuf in, int max) {
        int size = BedrockBinary.readUnsignedVarInt(in);
        if (size < 0 || size > max) throw new IllegalArgumentException("Skin field limit");
        return size;
    }

    private static void skip(ByteBuf in, int limit) { in.skipBytes(count(in, limit)); }

    static PlayerSkinPacket read(ByteBuf in) { return read(in, SkinPolicy.server); }

    static PlayerSkinPacket read(ByteBuf in, SkinPolicy policy) {
        if (in.readableBytes() > 1024 * 1024) throw new IllegalArgumentException("Skin size limit");
        UUID player = BedrockBinary.readUuid(in);
        skip(in, 1024);
        String patch = BedrockBinary.readString(in, 16384);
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
        int cw = in.readIntLE(), ch = in.readIntLE();
        byte[] cape = BedrockBinary.readByteArray(in, 65536);
        skip(in, 524288);
        skip(in, 256);
        skip(in, 131072);
        skip(in, 1024);
        skip(in, 2048);
        int arms = in.readUnsignedByte();
        in.skipBytes(4);
        var requested = new ArrayList<String>();
        int pieces = count(in, 128);
        for (int i = 0; i < pieces; i++) {
            requested.add(BedrockBinary.readString(in, 1024));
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
        return new PlayerSkinPacket(player, Skin.validated(w, h, arms == 0, image, cw, ch, cape, patch,
                persona, requested, policy));
    }
}
