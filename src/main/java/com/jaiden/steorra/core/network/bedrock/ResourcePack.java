package com.jaiden.steorra.core.network.bedrock;

import com.jaiden.steorra.core.network.bedrock.packet.ResourcePackDataInfoPacket;
import java.util.List;
import java.util.UUID;

/** Preloaded pack. All methods must be nonblocking. */
public interface ResourcePack {
    UUID id();
    String version();
    int size();
    int chunkSize();
    int chunkCount();
    boolean matches(String requested);
    ResourcePackDataInfoPacket dataInfo(List<String> requested);
    byte[] chunk(int index);
}
