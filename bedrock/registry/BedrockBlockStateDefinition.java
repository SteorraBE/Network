package com.jaiden.steorra.core.network.bedrock.registry;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public record BedrockBlockStateDefinition(String identifier, Map<String, Object> states, int version) {
    public BedrockBlockStateDefinition {
        Objects.requireNonNull(identifier, "identifier");
        states = Collections.unmodifiableMap(new LinkedHashMap<>(Objects.requireNonNull(states, "states")));
    }
}
