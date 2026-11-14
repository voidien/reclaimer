package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoleWatch;
import com.voidreclaimer.blackhole.BlackHoles;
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
     * A player is told of the black hole nearest them, its middle, edge, pull and reach, from 1.5 times its reach in; beyond that, and
     * anywhere but deep space, of none. The batch of the pull's test, so the mass test never changes the black hole under it.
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
        helper.assertTrue(BlackHoleWatch.near(space, centre.add(0, 0, -1.45 * hole.reach())).near(), "not told at 1.45 times its reach");
        BlackHoleNearPayload beyond = BlackHoleWatch.near(space, centre.add(0, 0, -1.55 * hole.reach()));
        helper.assertTrue(!beyond.near() && beyond.equals(BlackHoleNearPayload.NONE), "told of it from 1.55 times its reach: " + beyond);
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        helper.assertTrue(!BlackHoleWatch.near(overworld, centre).near(), "told of a black hole in the overworld");
        helper.succeed();
    }
}
