package com.voidreclaimer.gametest.blackholes;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.event.BlackHoleFoundEvent;
import com.voidreclaimer.api.event.RelicLogDecodedEvent;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.blackhole.BlackHoleWatch;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.relic.Relics;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The logs that find a black hole, and Event Horizon (black holes Phase 3 PR 5). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlackHoleLogGameTests {
    private BlackHoleLogGameTests() {}

    /**
     * A log tagged {@code #void_reclaimer:finds_black_hole} decoded at a Monolith on Earth finds the black hole of deep space nearest the
     * Monolith's x and z, told to addons as decoded with no finder: the built-in "Watch", and a test pack's own log the pack tags. A log
     * not tagged ("Handover") finds nothing, nor does a decode another listener cancels (the test pack's refused kind).
     */
    @GameTest(template = "empty")
    public static void aTaggedLogFindsTheBlackHoleNearestItsMonolith(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        helper.assertTrue(earth != null, "no ruined Earth");
        BlackHoles.Hole hole = BlackHoleKnownGameTests.eastOfSpawn(space, 25);
        helper.assertTrue(hole != null, "no black hole twenty-five regions east of spawn");
        BlackHoles.forget(space, hole.spot());
        BlockPos monolith = BlockPos.containing(hole.centre().x + 40, 80, hole.centre().z - 30);
        List<BlackHoleFoundEvent> told = new ArrayList<>();
        Consumer<BlackHoleFoundEvent> addon = event -> told.add(event);
        NeoForge.EVENT_BUS.addListener(addon);
        try {
            NeoForge.EVENT_BUS.post(new RelicLogDecodedEvent(earth, monolith, Relics.MIND, log(VoidReclaimer.id("relic_log_handover"))));
            helper.assertTrue(!BlackHoles.found(space, hole.spot()) && told.isEmpty(), "a log not tagged found a black hole");
            NeoForge.EVENT_BUS.post(new RelicLogDecodedEvent(earth, monolith, TestEventListeners.REFUSED_LOG_KIND, Milestones.LOG_THE_WATCH));
            helper.assertTrue(!BlackHoles.found(space, hole.spot()) && told.isEmpty(), "a cancelled decode found a black hole");

            NeoForge.EVENT_BUS.post(new RelicLogDecodedEvent(earth, monolith, Relics.MIND, Milestones.LOG_THE_WATCH));
            helper.assertTrue(BlackHoles.found(space, hole.spot()), "the Watch log did not find the black hole nearest its Monolith");
            helper.assertTrue(told.size() == 1, "addons were told " + told.size() + " times of one decoded find");
            BlackHoleFoundEvent event = told.get(0);
            helper.assertTrue(event.getLevel() == space && event.getCentre().equals(hole.centre()) && BlackHoleFoundEvent.DECODED.equals(event.getHow())
                    && event.getFinder() == null, "addons were told of it at " + event.getCentre() + ", found by " + event.getHow() + " by " + event.getFinder());

            BlackHoles.forget(space, hole.spot());
            told.clear();
            NeoForge.EVENT_BUS.post(new RelicLogDecodedEvent(earth, monolith, Relics.MIND,
                    log(ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "marked_log"))));
            helper.assertTrue(BlackHoles.found(space, hole.spot()) && told.size() == 1, "a log a datapack tags did not find the black hole");
        } finally {
            NeoForge.EVENT_BUS.unregister(addon);
            BlackHoles.forget(space, hole.spot());
        }
        helper.succeed();
    }

    /** A player whose body comes within a black hole's pull is given Event Horizon; one only warned of it, outside the pull, is not. */
    @GameTest(template = "empty")
    public static void comingWithinThePullGivesEventHorizon(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoleKnownGameTests.eastOfSpawn(space, 27);
        helper.assertTrue(hole != null, "no black hole twenty-seven regions east of spawn");
        BlackHoles.forget(space, hole.spot());
        Vec3 outside = hole.centre().add(1.2 * hole.reach(), 0, 0);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, outside.x, outside.y, outside.z);
        try {
            BlackHoleWatch.watch(space, outside, player);
            helper.assertTrue(!Replicator.data(player).isUnlocked(Milestones.EVENT_HORIZON), "a player outside the pull was given Event Horizon");
            Vec3 inside = hole.centre().add(0.5 * hole.reach(), 0, 0);
            player.teleportTo(inside.x, inside.y, inside.z);
            BlackHoleWatch.watch(space, inside, player);
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.EVENT_HORIZON), "a player within the pull was not given Event Horizon");
        } finally {
            TestPlayers.remove(player);
            BlackHoles.forget(space, hole.spot());
        }
        helper.succeed();
    }

    private static ResourceKey<Milestone> log(ResourceLocation id) {
        return ResourceKey.create(VoidReclaimerRegistries.MILESTONE, id);
    }
}
