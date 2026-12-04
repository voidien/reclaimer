package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.BlackHoleFoundEvent;
import com.voidreclaimer.blackhole.BlackHoleField;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.blackhole.SurveyProbes;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.blackholes.BlackHoleKnownGameTests;
import com.voidreclaimer.probe.ProbeFlights;
import com.voidreclaimer.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What a Survey Probe does where it lands (black holes Phase 3 PR 4), nineteen regions east of spawn. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SurveyProbeGameTests {
    /** How far from the black hole it lands: well outside its pull, well inside the survey's range. */
    private static final int OFF = 3_000;
    /** How far past the survey's range the test looks, to see that nothing there was found. */
    private static final int RING = 5_000;

    private SurveyProbeGameTests() {}

    /**
     * Landed, a Survey Probe finds every black hole within its range by the true distance, and none past it, for good, told to addons as
     * {@link BlackHoleFoundEvent#SURVEYED} with its owner as the finder; it is used up, so nothing is put out where it lands.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aSurveyProbeFindsEveryBlackHoleInItsRangeAndIsUsedUp(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoleKnownGameTests.eastOfSpawn(space, 19);
        helper.assertTrue(hole != null, "no black hole nineteen regions east of spawn");
        double range = Config.SURVEY_PROBE_RANGE.get();
        helper.assertTrue(hole.reach() < OFF && OFF < range && range + RING < 21_000, "the test's landing is in the pull, or out of the survey's range");
        BlockPos target = BlockPos.containing(hole.centre().add(OFF, 0.0, 0.0));
        BlackHoleField field = BlackHoles.fieldOf(space);
        // Every black hole the survey could reach, and a ring past it, starts unfound. Not so far that it takes in the black holes of
        // regions 17 and 21, at least 21,000 blocks off, which other tests of the batch find or fire at.
        List<BlackHoleField.Spot> around = field.near(target.getX() + 0.5, target.getZ() + 0.5, range + RING);
        around.forEach(spot -> BlackHoles.forget(space, spot));
        ServerPlayer owner = TestPlayers.survivalInDeepSpace(helper, target.getX() + 0.5, target.getY() + 40.0, target.getZ() + 0.5);
        // Entity ticking, so a payload put out as an item would show in the lookup at the end.
        TestAreas.inEntityTickingArea(helper, target, 2, () -> {
            List<BlackHoleFoundEvent> told = new ArrayList<>();
            Consumer<BlackHoleFoundEvent> addon = event -> told.add(event);
            NeoForge.EVENT_BUS.addListener(addon);
            ProbeFlights.launch(space, new ItemStack(ModItems.SURVEY_PROBE.get()), target, owner.getUUID(), 1);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(ProbeFlights.of(space).stream().anyMatch(f -> f.target().equals(target) && f.delivered()),
                            "it has not landed"))
                    .thenExecute(() -> {
                        NeoForge.EVENT_BUS.unregister(addon);
                        try {
                            Vec3 landed = Vec3.atCenterOf(target);
                            for (BlackHoleField.Spot spot : around) {
                                boolean within = spot.centre().distanceTo(landed) <= range;
                                helper.assertTrue(BlackHoles.found(space, spot) == within, "the black hole at " + spot.centre() + ", "
                                        + Math.round(spot.centre().distanceTo(landed)) + " blocks off, is " + (within ? "not found" : "found"));
                            }
                            helper.assertTrue(BlackHoles.found(space, hole.spot()), "the black hole beside it was not found");
                            // Other tests in the batch find their own black holes: only these count.
                            List<BlackHoleFoundEvent> ours = told.stream().filter(e -> around.stream().anyMatch(spot -> spot.centre().equals(e.getCentre()))).toList();
                            helper.assertTrue(!ours.isEmpty() && ours.stream().allMatch(e -> BlackHoleFoundEvent.SURVEYED.equals(e.getHow()) && e.getFinder() == owner),
                                    "addons were told " + ours.stream().map(e -> e.getHow() + " by " + e.getFinder()).toList());
                            List<ItemEntity> out = space.getEntitiesOfClass(ItemEntity.class, new AABB(target).inflate(8.0),
                                    item -> item.getItem().is(ModItems.SURVEY_PROBE.get()));
                            helper.assertTrue(out.isEmpty(), "a used-up probe was put out as an item: " + out.size());
                        } finally {
                            ProbeFlights.forget(space, target);
                            around.forEach(spot -> BlackHoles.forget(space, spot));
                            TestPlayers.remove(owner);
                        }
                    })
                    .thenSucceed();
        });
    }

    /**
     * Only a payload tagged {@code #void_reclaimer:black_hole_surveys} surveys: a probe carrying anything else lands as before, three
     * thousand blocks from a black hole twenty-three regions east of spawn, and finds nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aProbeWithoutTheSurveyTagFindsNothing(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoleKnownGameTests.eastOfSpawn(space, 23);
        helper.assertTrue(hole != null, "no black hole twenty-three regions east of spawn");
        BlackHoles.forget(space, hole.spot());
        BlockPos target = BlockPos.containing(hole.centre().add(OFF, 0.0, 0.0));
        ServerPlayer owner = TestPlayers.survivalInDeepSpace(helper, target.getX() + 0.5, target.getY() + 40.0, target.getZ() + 0.5);
        TestAreas.inEntityTickingArea(helper, target, 2, () -> {
            ProbeFlights.launch(space, new ItemStack(Items.STICK), target, owner.getUUID(), 1);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(ProbeFlights.of(space).stream().anyMatch(f -> f.target().equals(target) && f.delivered()),
                            "it has not landed"))
                    .thenExecute(() -> {
                        try {
                            helper.assertTrue(!BlackHoles.found(space, hole.spot()), "a probe carrying a stick found the black hole beside it");
                        } finally {
                            ProbeFlights.forget(space, target);
                            space.getEntitiesOfClass(ItemEntity.class, new AABB(target).inflate(8.0), item -> item.getItem().is(Items.STICK))
                                    .forEach(ItemEntity::discard);
                            BlackHoles.forget(space, hole.spot());
                            TestPlayers.remove(owner);
                        }
                    })
                    .thenSucceed();
        });
    }

    /**
     * A survey goes by the true distance, height and all, not by the distance across the plane: a black hole twenty-nine regions east of
     * spawn, 900 blocks off across the plane and 500 above (1,030 in all) from a survey of range 1,000, is not found; 300 above (948), it is.
     */
    @GameTest(template = "empty")
    public static void aSurveyGoesByTheTrueDistance(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoleKnownGameTests.eastOfSpawn(space, 29);
        helper.assertTrue(hole != null, "no black hole twenty-nine regions east of spawn");
        BlackHoles.forget(space, hole.spot());
        try {
            List<BlackHoles.Hole> past = SurveyProbes.survey(space, hole.centre().add(900, 500, 0), 1_000, null);
            helper.assertTrue(past.isEmpty() && !BlackHoles.found(space, hole.spot()), "a survey 1,030 blocks off found " + past.size());
            List<BlackHoles.Hole> within = SurveyProbes.survey(space, hole.centre().add(900, 300, 0), 1_000, null);
            helper.assertTrue(within.size() == 1 && within.get(0).spot().equals(hole.spot()) && BlackHoles.found(space, hole.spot()),
                    "a survey 948 blocks off found " + within.size());
            helper.succeed();
        } finally {
            BlackHoles.forget(space, hole.spot());
        }
    }
}
