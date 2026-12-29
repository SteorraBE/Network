package com.jaiden.steorra.core.network.nethernet;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class NetherNetPacingTest {
    @Test void leavesRoomForGameplayAndStopsWhenBacklogged() {
        assertEquals(16384, NetherNetSession.terrainBudget(0, 65536));
        assertEquals(8192, NetherNetSession.terrainBudget(0, 4096));
        assertEquals(1024, NetherNetSession.terrainBudget(7168, 16384));
        assertEquals(0, NetherNetSession.terrainBudget(8192, 16384));
        assertEquals(0, NetherNetSession.terrainBudget(65536, 0));
        assertEquals(0, NetherNetSession.terrainBudget(32768, 1000000));
    }
}
