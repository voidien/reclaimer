package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.space.SpawnChunks;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * {@link SpawnChunks}: a new world's {@code spawnChunkRadius} goes to 0 from vanilla's default, and a value the player chose stays. Run on
 * copies of the rules, never the test server's own (which keeps its spawn chunks).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SpawnChunksGameTests {

    private SpawnChunksGameTests() {}

    @GameTest(template = "empty")
    public static void aNewWorldDropsItsSpawnChunksButKeepsAChosenRadius(GameTestHelper helper) {
        GameRules fresh = new GameRules();
        helper.assertTrue(fresh.getInt(GameRules.RULE_SPAWN_CHUNK_RADIUS) == SpawnChunks.VANILLA_DEFAULT, "Vanilla's default should be 2");
        helper.assertTrue(SpawnChunks.forNewWorld(fresh), "A new world at the default should change");
        helper.assertTrue(fresh.getInt(GameRules.RULE_SPAWN_CHUNK_RADIUS) == 0, "A new world should have no spawn chunks");

        GameRules chosen = new GameRules();
        chosen.getRule(GameRules.RULE_SPAWN_CHUNK_RADIUS).set(5, null);
        helper.assertFalse(SpawnChunks.forNewWorld(chosen), "A radius chosen on the create-world screen should not change");
        helper.assertTrue(chosen.getInt(GameRules.RULE_SPAWN_CHUNK_RADIUS) == 5, "The chosen radius should stay 5");
        helper.succeed();
    }
}
