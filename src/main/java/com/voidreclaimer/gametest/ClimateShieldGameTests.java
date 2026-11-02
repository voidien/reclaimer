package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.earth.ClimateShield;
import com.voidreclaimer.earth.EarthRestoration;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.monolith.MonolithList;
import com.voidreclaimer.monolith.Monoliths;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.weather.SpaceWeatherTicker;
import com.voidreclaimer.weather.WeatherState;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Climate Shield, in a batch of its own: the sector map, the weather and the Shield are one value each for the whole test world. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ClimateShieldGameTests {
    private static final String BATCH = "climate_shield";
    private static final BlockPos NOWHERE = new BlockPos(100, 300, 100);

    private ClimateShieldGameTests() {}

    @GameTest(template = "empty", batch = BATCH)
    public static void itStartsOnceThePlanetIsHealedAndAMonolithStands(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        SectorMap before = SectorMap.of(earth);
        MonolithList monoliths = Monoliths.of(earth);
        try {
            EarthRestoration.set(earth, new SectorMap((1 << Sectors.COUNT) - 2));
            earth.setData(ModAttachments.MONOLITHS, MonolithList.EMPTY.with(new MonolithList.Entry(NOWHERE, true, true)));
            helper.assertFalse(ClimateShield.canStart(earth), "it could start with a sector still ruined");
            EarthRestoration.set(earth, new SectorMap((1 << Sectors.COUNT) - 1));
            helper.assertTrue(ClimateShield.canStart(earth), "it could not start with the planet healed and a Monolith up");
            earth.setData(ModAttachments.MONOLITHS, MonolithList.EMPTY.with(new MonolithList.Entry(NOWHERE, false, false)));
            helper.assertFalse(ClimateShield.canStart(earth), "a ghost of a Monolith counted");
            helper.succeed();
        } finally {
            earth.setData(ModAttachments.MONOLITHS, monoliths);
            EarthRestoration.set(earth, before);
        }
    }

    /** Up, it ends the storm over Earth and keeps another from coming, and the milestone follows. */
    @GameTest(template = "empty", batch = BATCH)
    public static void raisingItEndsTheStormsAndOpensTheMilestone(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 68_000.5, 80, 0.5);
        try {
            ClimateShield.lower(earth);
            earth.setData(ModAttachments.WEATHER, new WeatherState(Optional.of(VoidReclaimer.id("ion_storm")), 0, 100, 1f, -1));
            helper.assertTrue(SpaceWeatherTicker.signalLoss(earth) > 0.0, "the test's storm did nothing");
            Replicator.checkMilestones(player);
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.CLIMATE_SHIELD), "reached with the Shield down");

            int events = TestEventListeners.SHIELDS_RAISED.get();
            helper.assertTrue(ClimateShield.raise(earth), "it did not go up");
            helper.assertTrue(ClimateShield.isUp(earth) && ClimateShield.isUp(earth.getServer()), "it does not read as up");
            helper.assertFalse(ClimateShield.raise(earth), "it went up twice");
            helper.assertTrue(TestEventListeners.SHIELDS_RAISED.get() == events + 1, "the event fired " + (TestEventListeners.SHIELDS_RAISED.get() - events) + " times");
            helper.assertTrue(SpaceWeatherTicker.of(earth).weather().isEmpty(), "the storm outlived the Shield");
            helper.assertFalse(ClimateShield.isUp(helper.getLevel()), "it went up over another level");

            // Past its gap, nothing can start: there is nothing left that may come.
            earth.setData(ModAttachments.WEATHER, new WeatherState(Optional.empty(), 0, 0, 0f, 0));
            SpaceWeatherTicker.second(earth);
            helper.assertTrue(SpaceWeatherTicker.of(earth).weather().isEmpty(), "weather came over the Shield");

            Replicator.checkMilestones(player);
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.CLIMATE_SHIELD), "not reached with the Shield up");
            helper.succeed();
        } finally {
            ClimateShield.lower(earth);
            earth.setData(ModAttachments.WEATHER, WeatherState.NONE);
            TestPlayers.remove(player);
        }
    }
}
