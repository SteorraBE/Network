package com.jaiden.steorra.core.network.raknet;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RakNetPacingTest {
    @Test
    void terrainBudgetRecoversAfterCongestionAndLeavesSpaceForGameplay() {
        assertEquals(32768, RakNetSession.terrainBudget(45, 0, 1200));
        assertEquals(16384, RakNetSession.terrainBudget(150, 10, 1200));
        assertEquals(8192, RakNetSession.terrainBudget(300, 10, 1200));
        assertEquals(4096, RakNetSession.terrainBudget(300, 256, 1200));
        assertEquals(0, RakNetSession.terrainBudget(45, 496, 1200));
        assertEquals(1136, RakNetSession.terrainBudget(45, 495, 1200));
        assertEquals(32768, RakNetSession.terrainBudget(45, 0, 1200));
    }
}
