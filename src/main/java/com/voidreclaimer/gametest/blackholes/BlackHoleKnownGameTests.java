package com.voidreclaimer.gametest.blackholes;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.BlackHoleFoundEvent;
import com.voidreclaimer.blackhole.BlackHoleField;
import com.voidreclaimer.blackhole.BlackHolePull;
import com.voidreclaimer.blackhole.BlackHoleWatch;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.KnownBlackHolesPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A found black hole stays known for good (black holes Phase 3, PR 1, the owner's answers of 2026-11-14): coming within its pull finds
 * it, addons are told once ({@link BlackHoleFoundEvent}), and every player in its level is told of it for the HUD's marks
 * ({@link KnownBlackHolesPayload}). Each test takes its own black hole, some regions east of spawn, which no other test uses; the restart
 * half is {@code RestartGameTests.aFoundBlackHoleOutlivesARestart}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlackHoleKnownGameTests {
    private BlackHoleKnownGameTests() {}

    /**
     * The black hole of the region {@code regions} east of spawn's, itself rather than the nearest to a point, so no two tests' can be
     * the same one; null if it has none.
     */
    public static BlackHoles.Hole eastOfSpawn(ServerLevel space, int regions) {
        BlackHoleField field = BlackHoles.fieldOf(space);
        BlackHoleField.Spot spot = field == null ? null
                : field.in(field.regionOf(Config.SPAWN_X.get() + 0.5) + regions, field.regionOf(Config.SPAWN_Z.get() + 0.5));
        return spot == null ? null : BlackHoles.of(space, spot);
    }

    /**
     * Warned of, a black hole is not found; within its pull it is, for good, and addons are told once, with how and where; it is in the
     * list every player is told, as its middle, edge and kind: as there in deep space, as elsewhere on Earth (for the Signal Map); a new
     * mass keeps it found; forgotten (the debug command's way), its mark goes and its row stays.
     */
    @GameTest(template = "empty")
    public static void aBlackHoleABodyReachesIsFoundForGood(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = eastOfSpawn(space, 7);
        helper.assertTrue(hole != null, "no black hole seven regions east of spawn");
        BlackHoles.forget(space, hole.spot());
        List<BlackHoleFoundEvent> told = new ArrayList<>();
        Consumer<BlackHoleFoundEvent> addon = event -> told.add(event);
        NeoForge.EVENT_BUS.addListener(addon);
        try {
            Vec3 centre = hole.centre();
            BlackHoleWatch.watch(space, centre.add(1.2 * hole.reach(), 0, 0), null);
            helper.assertTrue(!BlackHoles.found(space, hole.spot()) && told.isEmpty() && !has(BlackHoleWatch.known(space), hole),
                    "a black hole a body was only warned of was found");
            BlackHoleWatch.watch(space, centre.add(0, 0, 0.9 * hole.reach()), null);
            helper.assertTrue(BlackHoles.found(space, hole.spot()), "a black hole a body came within the pull of was not found");
            helper.assertTrue(told.size() == 1, "addons were told " + told.size() + " times of a black hole found once");
            BlackHoleFoundEvent event = told.get(0);
            helper.assertTrue(event.getLevel() == space && event.getCentre().equals(centre) && event.getKind().equals(hole.kindId())
                    && event.getEdge() == hole.edge() && BlackHoleFoundEvent.REACHED.equals(event.getHow()) && event.getFinder() == null,
                    "addons were told of it as " + event.getKind() + " at " + event.getCentre() + ", found by " + event.getHow());
            helper.assertTrue(has(BlackHoleWatch.known(space), hole), "the found black hole is not in what the level's players are told: " + BlackHoleWatch.known(space));
            helper.assertTrue(BlackHoleWatch.known(helper.getLevel().getServer().overworld()).equals(KnownBlackHolesPayload.NONE),
                    "the overworld has found black holes of its own");
            KnownBlackHolesPayload there = BlackHoleWatch.told(space);
            helper.assertTrue(has(there, hole) && there.here(), "a player in deep space is not told of its found black hole as there: " + there);
            ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
            KnownBlackHolesPayload fromEarth = earth == null ? null : BlackHoleWatch.told(earth);
            helper.assertTrue(fromEarth != null && has(fromEarth, hole) && !fromEarth.here(),
                    "a player on Earth is not told of deep space's found black hole for the Signal Map, as not there: " + fromEarth);
            BlackHoleWatch.watch(space, centre.add(0, 0, 0.5 * hole.reach()), null);
            helper.assertTrue(told.size() == 1, "coming within its pull again told addons again: " + told.size());
            BlackHoles.setMass(space, hole, 1.3);
            helper.assertTrue(BlackHoles.found(space, hole.spot()), "a new mass made a found black hole unknown");
            helper.assertTrue(BlackHoles.unfind(space, hole.spot()) && !BlackHoles.found(space, hole.spot()) && !at(BlackHoleWatch.known(space), centre),
                    "forgotten, the black hole is still found, or still told of with its row kept: " + BlackHoleWatch.known(space));
            BlackHoles.Hole kept = BlackHoles.of(space, hole.spot());
            helper.assertTrue(BlackHoles.known(space, hole.spot()) && kept != null && kept.mass() == 1.3 && kept.kindId().equals(hole.kindId()),
                    "forgetting it lost its row: " + kept);
            helper.assertTrue(!BlackHoles.unfind(space, hole.spot()), "a black hole not found was forgotten again");
        } finally {
            NeoForge.EVENT_BUS.unregister(addon);
            BlackHoles.forget(space, hole.spot());
        }
        helper.succeed();
    }

    /** The debug command finds the black hole nearest the one who runs it, and forgets it; addons hear the command's way. */
    @GameTest(template = "empty")
    public static void theDebugCommandFindsAndForgetsTheNearestBlackHole(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = eastOfSpawn(space, 9);
        helper.assertTrue(hole != null, "no black hole nine regions east of spawn");
        BlackHoles.forget(space, hole.spot());
        List<BlackHoleFoundEvent> told = new ArrayList<>();
        Consumer<BlackHoleFoundEvent> addon = event -> told.add(event);
        NeoForge.EVENT_BUS.addListener(addon);
        try {
            var server = helper.getLevel().getServer();
            var source = server.createCommandSourceStack().withLevel(space).withPosition(hole.centre().add(3.0 * hole.reach(), 0, 0)).withSuppressedOutput();
            server.getCommands().performPrefixedCommand(source, "void_reclaimer debug blackhole find");
            helper.assertTrue(BlackHoles.found(space, hole.spot()), "the command did not find the nearest black hole");
            helper.assertTrue(told.size() == 1 && BlackHoleFoundEvent.COMMAND.equals(told.get(0).getHow()) && told.get(0).getFinder() == null,
                    "addons were told " + told.size() + " times, the first as found by " + (told.isEmpty() ? "nothing" : told.get(0).getHow()));
            server.getCommands().performPrefixedCommand(source, "void_reclaimer debug blackhole forget");
            helper.assertTrue(!BlackHoles.found(space, hole.spot()) && BlackHoles.known(space, hole.spot()), "the command did not forget it, keeping its row");
        } finally {
            NeoForge.EVENT_BUS.unregister(addon);
            BlackHoles.forget(space, hole.spot());
        }
        helper.succeed();
    }

    /**
     * The pull keeps the black holes it finds for the rest of the tick ({@code BlackHolePull}), so every loose thing's ask is cheap; a change
     * to the level's rows in that tick is seen by the very next ask all the same, a new mass and a forgotten row alike.
     */
    @GameTest(template = "empty")
    public static void aBlackHoleChangedThisTickIsReadAgainByThePull(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = eastOfSpawn(space, 71);
        helper.assertTrue(hole != null, "no black hole 71 regions east of spawn");
        BlackHoles.forget(space, hole.spot());
        try {
            Vec3 near = hole.centre().add(100.0, 0.0, 0.0);
            BlackHoles.Hole before = BlackHolePull.nearest(space, near.x, near.z);
            helper.assertTrue(before != null && before.spot().equals(hole.spot()) && before.mass() == 1.0,
                    "the pull did not find the black hole 100 blocks off at its first mass: " + before);
            BlackHoles.setMass(space, hole, 1.7);
            BlackHoles.Hole heavier = BlackHolePull.nearest(space, near.x, near.z);
            helper.assertTrue(heavier != null && heavier.mass() == 1.7, "a mass set this tick was not seen by the pull: " + heavier);
            BlackHoles.forget(space, hole.spot());
            BlackHoles.Hole again = BlackHolePull.nearest(space, near.x, near.z);
            helper.assertTrue(again != null && again.mass() == 1.0, "a row forgotten this tick was still seen by the pull: " + again);
            // Asked across the regions round it in this one tick, the pull finds what a lookup made afresh finds, wherever it is asked.
            for (int i = 0; i < 49; i++) {
                Vec3 at = hole.centre().add((i % 7 - 3) * 9_000.0 + 1_234.5, 0.0, (i / 7 - 3) * 9_000.0 - 2_345.5);
                BlackHoles.Hole kept = BlackHolePull.nearest(space, at.x, at.z);
                BlackHoles.Hole fresh = BlackHoles.nearest(space, at, 1);
                helper.assertTrue(java.util.Objects.equals(kept, fresh), "at " + at + " the pull found " + kept + ", a fresh lookup " + fresh);
            }
        } finally {
            BlackHoles.forget(space, hole.spot());
        }
        helper.succeed();
    }

    /** Whether {@code payload} tells of a black hole at {@code centre}, whatever its edge. */
    static boolean at(KnownBlackHolesPayload payload, Vec3 centre) {
        return payload.holes().stream().anyMatch(known -> known.centre().equals(centre));
    }

    /** Whether {@code payload} tells of {@code hole}: its middle, edge and kind. */
    public static boolean has(KnownBlackHolesPayload payload, BlackHoles.Hole hole) {
        return payload.holes().contains(new KnownBlackHolesPayload.Known(hole.centre(), hole.edge(), hole.kindId()));
    }
}
