package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockBinary;
import io.netty.buffer.ByteBuf;
import org.jose4j.json.JsonUtil;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class SkinPolicy {
    static volatile SkinPolicy server = new SkinPolicy();

    private SkinPolicy() {}

    public static void initialize() {
        Path path = Path.of("skins", "approved.json");
        try {
            if (Files.notExists(path)) {
                Files.createDirectories(path.getParent());
                Files.writeString(path, "{\"models\": [], \"pieces\": []}\n", java.nio.file.StandardOpenOption.CREATE_NEW);
            }
        } catch (java.io.IOException unavailable) {
            System.err.println("[Bedrock] Could not create " + path);
        }
        server = load(path);
    }

    private final Map<String, String> models = new HashMap<>();
    private final Map<String, Piece> pieces = new HashMap<>();

    record Piece(String id, int type, UUID pack, boolean primary, String product) {
        void write(ByteBuf out) {
            BedrockBinary.writeString(out, id);
            out.writeIntLE(type);
            BedrockBinary.writeUuid(out, pack);
            out.writeBoolean(primary);
            BedrockBinary.writeString(out, product);
        }
    }

    record Appearance(String model, String geometry, List<Piece> pieces) {}

    static SkinPolicy load(Path path) {
        var policy = new SkinPolicy();
        if (Files.notExists(path)) return policy;
        try {
            if (Files.size(path) > 4194304) throw new IllegalArgumentException("Catalogue too large");
            var config = JsonUtil.parseJson(Files.readString(path));
            for (Object entry : (List<?>) config.getOrDefault("models", List.of())) {
                if (!(entry instanceof Map<?, ?> model) || !(model.get("description") instanceof Map<?, ?> desc)
                        || !(desc.get("identifier") instanceof String name)
                        || !name.matches("geometry[.][a-zA-Z0-9_.-]{1,120}") || name.startsWith("geometry.humanoid.")
                        || !(model.get("bones") instanceof List<?> bones) || bones.isEmpty() || bones.size() > 128)
                    throw new IllegalArgumentException("Invalid model");
                String geometry = JsonUtil.toJson(Map.of("format_version", "1.12.0", "minecraft:geometry", List.of(model)));
                if (geometry.getBytes(StandardCharsets.UTF_8).length > 131072 || policy.models.put(name, geometry) != null)
                    throw new IllegalArgumentException("Oversized or duplicate model");
            }
            for (Object entry : (List<?>) config.getOrDefault("pieces", List.of())) {
                if (!(entry instanceof Map<?, ?> row) || !(row.get("id") instanceof String id)
                        || !id.matches("[a-zA-Z0-9_.:-]{1,128}") || !(row.get("type") instanceof Long type)
                        || type < 1 || type > 26) throw new IllegalArgumentException("Invalid persona piece");
                var pack = UUID.fromString((String) row.get("pack"));
                String product = row.get("product") instanceof String value ? value : "";
                var piece = new Piece(id, type.intValue(), pack, Boolean.TRUE.equals(row.get("default")), product);
                if (product.length() > 128 || policy.pieces.put(id, piece) != null)
                    throw new IllegalArgumentException("Invalid or duplicate persona piece");
            }
            return policy;
        } catch (Exception invalid) {
            System.err.println("[Bedrock] Invalid skin catalogue, custom models and persona pieces disabled");
            return new SkinPolicy();
        }
    }

    Appearance resolve(String patch, boolean persona, List<String> requested, boolean slim) {
        var approved = new ArrayList<Piece>();
        var used = new HashSet<Integer>();
        if (persona && requested.size() <= 32) {
            for (String id : requested) {
                var piece = pieces.get(id);
                if (piece == null || !used.add(piece.type())) {
                    approved.clear();
                    break;
                }
                approved.add(piece);
            }
        }
        String model = "";
        if (!models.isEmpty() && (!persona || !approved.isEmpty()) && patch.length() <= 16384) {
            try {
                var resource = JsonUtil.parseJson(patch);
                if (resource.get("geometry") instanceof Map<?, ?> map && map.get("default") instanceof String name
                        && models.containsKey(name)) model = name;
            } catch (Exception ignored) {
                model = "";
            }
        }
        if (model.isEmpty()) model = "geometry.humanoid.custom" + (slim ? "Slim" : "");
        return new Appearance(model, models.getOrDefault(model, "{}"), List.copyOf(approved));
    }
}
