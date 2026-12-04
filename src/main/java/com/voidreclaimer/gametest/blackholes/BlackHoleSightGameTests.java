package com.voidreclaimer.gametest.blackholes;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoleSight;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.BlackHoleSightPayload;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What a player is told of the black holes in sight from afar (black holes Phase 3 PR 2, {@link BlackHoleSight}). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlackHoleSightGameTests {
    private BlackHoleSightGameTests() {}

    /**
     * A black hole is in the list from its kind's sight in, with its middle, edge and sight, and not from farther off; a new mass shows as
     * a new edge; seeing it finds nothing; no other level has any in sight. A black hole thirteen regions east of spawn, which no other
     * test uses.
     */
    @GameTest(template = "empty")
    public static void aBlackHoleIsSeenFromItsKindsSight(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoleKnownGameTests.eastOfSpawn(space, 13);
        helper.assertTrue(hole != null, "no black hole thirteen regions east of spawn");
        BlackHoles.forget(space, hole.spot());
        try {
            Vec3 centre = hole.centre();
            double sight = hole.kind().sight();
            helper.assertTrue(sight > 0, "the " + hole.kindId() + " kind is never seen from afar");
            BlackHoleSightPayload near = BlackHoleSight.seen(space, centre.add(0.5 * sight, 0, 0));
            helper.assertTrue(near.holes().contains(new BlackHoleSightPayload.Seen(centre, hole.edge(), sight)),
                    "a black hole half its sight off is not in sight, or not as it is: " + near);
            helper.assertTrue(lists(BlackHoleSight.seen(space, centre.add(0, 0, sight - 20)), hole), "not in sight 20 blocks inside its sight");
            helper.assertTrue(!lists(BlackHoleSight.seen(space, centre.add(0, 0, sight + 20)), hole), "in sight 20 blocks past its sight");
            helper.assertTrue(!BlackHoles.known(space, hole.spot()), "seeing a black hole from afar gave it a row");
            BlackHoles.setMass(space, hole, 2.0);
            BlackHoleSightPayload grown = BlackHoleSight.seen(space, centre.add(0.5 * sight, 0, 0));
            helper.assertTrue(grown.holes().contains(new BlackHoleSightPayload.Seen(centre, 2.0 * hole.edge(), sight)),
                    "a black hole of twice the mass is not seen with twice the edge: " + grown);
            ServerLevel overworld = helper.getLevel().getServer().overworld();
            helper.assertTrue(BlackHoleSight.seen(overworld, centre).equals(BlackHoleSightPayload.NONE), "the overworld has black holes in sight");
        } finally {
            BlackHoles.forget(space, hole.spot());
        }
        helper.succeed();
    }

    /** Whether {@code payload} lists the black hole at {@code hole}'s middle. */
    private static boolean lists(BlackHoleSightPayload payload, BlackHoles.Hole hole) {
        return payload.holes().stream().anyMatch(seen -> seen.centre().equals(hole.centre()));
    }
}
