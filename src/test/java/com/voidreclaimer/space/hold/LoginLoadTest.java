package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

/** Which waits for a vessel load its last place (hold-login-load), and the chunk that place is in. */
class LoginLoadTest {
    /** Only a player back from a login, waiting for a vessel not loaded, not gone, whose last place is remembered, loads it. */
    @Test
    void onlyALoginsWaitForAVesselStillAwayLoadsIt() {
        assertTrue(LoginLoad.wants(true, true, false, false, true), "a player back from a login, its vessel away");
        assertFalse(LoginLoad.wants(false, true, false, false, true), "a mob loaded from its chunk loads nothing: its chunk loads its vessel");
        assertFalse(LoginLoad.wants(true, false, false, false, true), "a vessel unloaded under a player who is here is not loaded again");
        assertFalse(LoginLoad.wants(true, true, true, false, true), "a vessel already loaded needs no ticket");
        assertFalse(LoginLoad.wants(true, true, false, true, true), "a vessel removed for good never comes back");
        assertFalse(LoginLoad.wants(true, true, false, false, false), "with no last place remembered there is nowhere to load");
    }

    /** The chunk of a place rounds down on both sides of zero, as a block's does. */
    @Test
    void theLastPlacesChunkRoundsDown() {
        assertEquals(new ChunkPos(0, 0), LoginLoad.chunk(0.0, 15.99));
        assertEquals(new ChunkPos(-1, -1), LoginLoad.chunk(-0.01, -16.0));
        assertEquals(new ChunkPos(-2, 1), LoginLoad.chunk(-16.5, 31.0));
        assertEquals(new ChunkPos(19_625, -63), LoginLoad.chunk(314_000.5, -1_000.0));
    }
}
