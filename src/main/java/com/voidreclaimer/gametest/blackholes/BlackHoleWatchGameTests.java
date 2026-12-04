package com.voidreclaimer.gametest.blackholes;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoleWatch;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.BlackHoleNearPayload;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What a player's client is told of the black holes near them (black holes Phase 2, {@link BlackHoleWatch}). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlackHoleWatchGameTests {
    private BlackHoleWatchGameTests() {}

    /**
     * A player is told of the black hole nearest them, its middle, edge, pull and reach, and how far out its inner band wears a body
     * (known issue L163), from 1.5 times its reach in; beyond that, and anywhere but deep space, of none. The batch of the pull's test, so
     * the mass test never changes the black hole under it.
     */
    @GameTest(template = "empty", batch = "black_hole_pull")
    public static void aPlayerNearABlackHoleIsToldOfIt(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        Vec3 centre = hole.centre();
        BlackHoleNearPayload inReach = BlackHoleWatch.near(space, centre.add(hole.reach(), 0, 0));
        helper.assertTrue(inReach.near() && inReach.edge() == hole.edge() && inReach.strength() == hole.strength() && inReach.reach() == hole.reach()
                && new Vec3(inReach.x(), inReach.y(), inReach.z()).equals(centre), "at its reach, told " + inReach + " of " + hole);
        helper.assertTrue(inReach.band() == hole.innerBand() && inReach.band() > hole.edge(), "told of its inner band as " + inReach.band()
                + ", not " + hole.innerBand() + " (bodyWearPerSecond " + Config.BLACK_HOLE_BODY_WEAR.get() + ")");
        helper.assertTrue(BlackHoleWatch.near(space, centre.add(0, 0, -1.45 * hole.reach())).near(), "not told at 1.45 times its reach");
        BlackHoleNearPayload beyond = BlackHoleWatch.near(space, centre.add(0, 0, -1.55 * hole.reach()));
        helper.assertTrue(!beyond.near() && beyond.equals(BlackHoleNearPayload.NONE), "told of it from 1.55 times its reach: " + beyond);
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        helper.assertTrue(!BlackHoleWatch.near(overworld, centre).near(), "told of a black hole in the overworld");
        helper.succeed();
    }

    /**
     * A black hole a body comes within reach of gets a row, so it keeps the kind it is then (the owner's answer of 2026-11-13); one only
     * warned of gets none, and a row already there is kept as it is. A black hole five regions east of spawn, which no other test uses.
     */
    @GameTest(template = "empty")
    public static void aBlackHoleABodyReachesIsRemembered(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Vec3 east = new Vec3(Config.SPAWN_X.get() + 5.0 * Config.BLACK_HOLE_REGION.get(), Config.SPAWN_Y.get(), Config.SPAWN_Z.get());
        BlackHoles.Hole hole = BlackHoles.nearest(space, east, 1);
        helper.assertTrue(hole != null, "no black hole five regions east of spawn");
        BlackHoles.forget(space, hole.spot());
        try {
            Vec3 centre = hole.centre();
            helper.assertTrue(BlackHoleWatch.watch(space, centre.add(1.2 * hole.reach(), 0, 0), null).near() && !BlackHoles.known(space, hole.spot()),
                    "a black hole a body was only warned of got a row");
            BlackHoleWatch.watch(space, centre.add(0, 0, 0.9 * hole.reach()), null);
            BlackHoles.Hole kept = BlackHoles.of(space, hole.spot());
            helper.assertTrue(BlackHoles.known(space, hole.spot()) && kept != null && kept.kindId().equals(hole.kindId()) && kept.mass() == 1.0,
                    "a black hole a body came within reach of has no row of its kind: " + kept);
            BlackHoles.setMass(space, hole, 1.4);
            BlackHoleWatch.watch(space, centre.add(0, 0, 0.9 * hole.reach()), null);
            BlackHoles.Hole again = BlackHoles.of(space, hole.spot());
            helper.assertTrue(again != null && again.mass() == 1.4, "coming within reach again wrote over the row: " + again);
        } finally {
            BlackHoles.forget(space, hole.spot());
        }
        helper.succeed();
    }
}
