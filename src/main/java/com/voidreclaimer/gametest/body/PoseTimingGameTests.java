package com.voidreclaimer.gametest.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * A measurement the orbit catch-up's wake needs (black holes Phase 5, the second design's hooks): a vessel teleported during the server
 * tick, after the levels have ticked (where a GameTest step runs, as the wake's server-tick handler will), shows its new place in its
 * {@code logicalPose} at once, or only from the next tick. The edge's chord check ({@code BlackHoleShips}) and the crash's last places
 * ({@code ShipCrash}) read that pose, so the wake must know which.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PoseTimingGameTests {
    private PoseTimingGameTests() {}

    /** Teleported 8 blocks along x in a step after the levels ticked, a deck's pose shows its new place at once, and still a tick later. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "pose_timing")
    public static void aTeleportedDecksPoseShowsItsNewPlaceAtOnce(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(6_500, 230, 400);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            boolean[] once = new boolean[2];
            helper.runAfterDelay(5, () -> {
                if (once[0]) {
                    return;
                }
                once[0] = true;
                Vector3d from = new Vector3d(deck.ship().logicalPose().position());
                Vector3d to = new Vector3d(from).add(8.0, 0.0, 0.0);
                RigidBodyHandle.of(deck.ship()).teleport(to, new Quaterniond(deck.ship().logicalPose().orientation()));
                double atOnce = new Vector3d(deck.ship().logicalPose().position()).distance(to);
                helper.runAfterDelay(1, () -> {
                    if (once[1]) {
                        return;
                    }
                    once[1] = true;
                    try {
                        double next = new Vector3d(deck.ship().logicalPose().position()).distance(to);
                        String seen = String.format(Locale.ROOT, "teleported 8 b: %.3f b off the new place at once (%s), %.3f b off a tick later",
                                atOnce, atOnce < 0.01 ? "the pose shows it in the same tick" : "the pose still shows the old place", next);
                        VoidReclaimer.LOGGER.info("POSE timing: {}", seen);
                        helper.assertTrue(next < 0.5, "a tick after a teleport, the deck's pose is not at its new place: " + seen);
                        // Measured 2026-11-29: it shows at once. The catch-up's wake relies on that, so a Sable update changing it fails here.
                        helper.assertTrue(atOnce < 0.01, "the pose no longer shows a teleport in the same tick: " + seen);
                        helper.succeed();
                    } finally {
                        deck.remove(space);
                    }
                });
            });
        });
    }
}
