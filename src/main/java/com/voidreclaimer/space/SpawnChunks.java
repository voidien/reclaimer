package com.voidreclaimer.space;

import com.voidreclaimer.VoidReclaimer;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * A new world starts with the game rule {@code spawnChunkRadius} at 0: players never spawn in the Overworld (`SpawnHandler`), so its spawn
 * chunks only cost ticks (0.11 ms a tick in the pack profile of 2026-12-16; the owner's yes the same day). Only when the world is created
 * (NeoForge's {@link LevelEvent.CreateSpawnPosition}, the Overworld's first spawn), and only where the rule still has vanilla's default: a
 * value set on the create-world screen is kept, and an existing world is never changed. Set back with {@code /gamerule spawnChunkRadius 2}.
 * The GameTest server keeps vanilla's: its tests are laid out near the Overworld's spawn.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class SpawnChunks {

    /** Vanilla's default of {@code spawnChunkRadius}. */
    public static final int VANILLA_DEFAULT = 2;

    private SpawnChunks() {}

    @SubscribeEvent
    static void onNewWorld(LevelEvent.CreateSpawnPosition event) {
        if (event.getLevel() instanceof ServerLevel level && !(level.getServer() instanceof GameTestServer)) {
            forNewWorld(level.getGameRules());
        }
    }

    /**
     * Sets {@code spawnChunkRadius} to 0 where it is still vanilla's default; returns whether it changed. No server is passed, so the rule's
     * own change hook (which moves the spawn ticket) does not run: the world is being created and adds its spawn ticket after this.
     */
    public static boolean forNewWorld(GameRules rules) {
        GameRules.IntegerValue radius = rules.getRule(GameRules.RULE_SPAWN_CHUNK_RADIUS);
        if (radius.get() != VANILLA_DEFAULT) return false;
        radius.set(0, null);
        return true;
    }
}
