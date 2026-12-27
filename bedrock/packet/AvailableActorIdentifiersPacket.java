package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.api.nbt.CompoundTag;
import com.jaiden.steorra.api.nbt.ListTag;
import com.jaiden.steorra.api.nbt.NbtFormat;
import com.jaiden.steorra.api.nbt.NbtIo;
import com.jaiden.steorra.api.nbt.NbtType;
import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;
import com.jaiden.steorra.core.gameplay.MobSpecies;

import java.util.Arrays;

public record AvailableActorIdentifiersPacket(byte[] identifiersNbt) implements BedrockPacket {
    public AvailableActorIdentifiersPacket {
        identifiersNbt = identifiersNbt.clone();
    }

    @Override
    public byte[] identifiersNbt() {
        return identifiersNbt.clone();
    }

    public static AvailableActorIdentifiersPacket supportedActors() {
        var actors = Arrays.stream(MobSpecies.values()).map(species -> CompoundTag.builder()
                .putString("id", species.identifier()).putInt("rid", species.actorId())
                .putString("bid", "").putBoolean("hasspawnegg", true).putBoolean("summonable", true).build()).toList();
        CompoundTag identifiers = CompoundTag.builder()
                .put("idlist", new ListTag(NbtType.COMPOUND, actors))
                .build();
        return new AvailableActorIdentifiersPacket(NbtIo.writeUnnamed(identifiers, NbtFormat.NETWORK));
    }

    @Override
    public int packetId() {
        return BedrockProtocol.AVAILABLE_ENTITY_IDENTIFIERS_PACKET;
    }
}
