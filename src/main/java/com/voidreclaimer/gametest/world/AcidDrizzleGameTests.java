package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.earth.AcidDrizzle;
import com.voidreclaimer.earth.EarthRestoration;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.earth.SpireGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Acid Drizzle wears a body under the open sky on ruined Earth, through the ordinary repairable wear. Bodies stand high over sector 15. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AcidDrizzleGameTests {
    /** Enough seconds for the slowest case here to pass a 1% step on every section. */
    private static final int SECONDS = 2_000;

    private AcidDrizzleGameTests() {}

    private interface Test {
        void run(ServerLevel earth, ServerPlayer player, BlockPos pos);
    }

    private static void onEarth(GameTestHelper helper, int x, Test test) {
        ServerLevel earth = SpireGameTests.earth(helper);
        BlockPos pos = new BlockPos(x, 220, 440);
        SpireGameTests.forceChunks(earth, pos, 2, true);
        helper.runAfterDelay(5, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0.5, 100, 0.5);
            try {
                player.teleportTo(earth, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0f, 0f);
                test.run(earth, player, pos);
            } finally {
                TestPlayers.remove(player);
                SpireGameTests.forceChunks(earth, pos, 2, false);
            }
        });
    }

    private static void seconds(ServerPlayer player, int count) {
        for (int i = 0; i < count; i++) {
            AcidDrizzle.second(player);
        }
    }

    private static boolean worn(ServerPlayer player) {
        return Bodies.data(player).sections().values().stream().anyMatch(section -> Wear.condition(section) < 1f);
    }

    private static boolean allWorn(ServerPlayer player) {
        return Bodies.data(player).sections().values().stream().allMatch(section -> Wear.condition(section) < 1f);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void drizzleWearsEverySectionUnderTheOpenSkyAndNeverBreaksOne(GameTestHelper helper) {
        onEarth(helper, 300, (earth, player, pos) -> {
            helper.assertTrue(EarthRestoration.map(earth.getServer()).count() < Sectors.COUNT, "the test needs an unrestored planet");
            helper.assertTrue(!Bodies.data(player).sections().isEmpty(), "a test body has sections");
            seconds(player, SECONDS);
            helper.assertTrue(allWorn(player), "not every section wore");
            seconds(player, 3_000_000 / 100);
            helper.assertTrue(Bodies.data(player).sections().values().stream().allMatch(section -> !section.isEmpty()), "a section broke");
            helper.assertTrue(player.isAlive() && player.getHealth() == player.getMaxHealth(), "the drizzle hurt the body");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRoofKeepsTheDrizzleOff(GameTestHelper helper) {
        onEarth(helper, 332, (earth, player, pos) -> {
            BlockPos roof = pos.above(4);
            earth.setBlock(roof, Blocks.STONE.defaultBlockState(), 3);
            try {
                helper.assertFalse(AcidDrizzle.underOpenSky(player), "a roof overhead reads as open sky");
                seconds(player, SECONDS);
                helper.assertFalse(worn(player), "wore under a roof");
            } finally {
                earth.setBlock(roof, Blocks.AIR.defaultBlockState(), 3);
            }
            helper.assertTrue(AcidDrizzle.underOpenSky(player), "the sky did not open again");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void restoredGroundHasNoDrizzle(GameTestHelper helper) {
        onEarth(helper, 364, (earth, player, pos) -> {
            int sector = Sectors.at(pos.getX(), pos.getZ());
            EarthRestoration.set(earth, SectorMap.of(earth).with(sector));
            try {
                seconds(player, SECONDS);
                helper.assertFalse(worn(player), "wore over a restored sector");
                helper.succeed();
            } finally {
                EarthRestoration.set(earth, SectorMap.of(earth).without(sector));
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "acid_drizzle_off")
    public static void theConfigSwitchesItOff(GameTestHelper helper) {
        onEarth(helper, 396, (earth, player, pos) -> {
            Config.EARTH_ACID_DRIZZLE.set(false);
            try {
                seconds(player, SECONDS);
                helper.assertFalse(worn(player), "wore with the drizzle switched off");
                helper.succeed();
            } finally {
                Config.EARTH_ACID_DRIZZLE.set(true);
            }
        });
    }

    /**
     * Earth's level no longer follows the overworld's rain and thunder ({@code mixin/EarthWeatherMixin}, the Lightning Calls page's row
     * {@code n1119h-light-vanilla}): with the overworld storming for 120 ticks, long enough for its thunder to pass 0.9, Earth's rain and
     * thunder stay at none. In a batch of its own, as the overworld's storm reaches every test plot in it.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "earth_weather")
    public static void vanillaRainAndThunderNeverReachEarthWhenTheOverworldStorms(GameTestHelper helper) {
        ServerLevel earth = SpireGameTests.earth(helper);
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        overworld.setWeatherParameters(0, 6_000, true, true);
        helper.runAfterDelay(120, () -> {
            boolean overworldStorms = overworld.isRaining() && overworld.isThundering();
            float rain = earth.getRainLevel(1.0F);
            float thunder = earth.getThunderLevel(1.0F);
            boolean raining = earth.isRaining();
            boolean thundering = earth.isThundering();
            overworld.setWeatherParameters(6_000, 0, false, false);
            overworld.setRainLevel(0.0F);
            overworld.setThunderLevel(0.0F);
            helper.assertTrue(overworldStorms, "the overworld never stormed, so this proves nothing");
            helper.assertTrue(!raining && !thundering && rain == 0.0F && thunder == 0.0F,
                    String.format(java.util.Locale.ROOT, "Earth followed the overworld's storm: rain %.2f, thunder %.2f", rain, thunder));
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void thereIsNoDrizzleInDeepSpace(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 133_000.5, 100, 0.5);
        try {
            seconds(player, SECONDS);
            helper.assertFalse(worn(player), "wore in deep space");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }
}
