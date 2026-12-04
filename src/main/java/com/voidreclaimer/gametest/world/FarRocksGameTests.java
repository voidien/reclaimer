package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.FarRocks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.WarmRuns;
import com.voidreclaimer.registry.ModBlocks;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/** Bare rock far out of the world is removed (`asteroid/FarRocks`, the owner's answer of 2026-11-26, row n1126i-far-rocks-pile-up). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FarRocksGameTests {
    private static final BlockPos AREA = new BlockPos(2_960, 230, 3_500);

    /** While set, the test listener keeps every far rock. It is the whole server's, so the test has a batch of its own. */
    public static volatile boolean keep;
    /** How many vessels `FarRockRemoveEvent` has asked about since the test last set this to 0. */
    public static volatile int asked;

    static {
        // A run that failed midway leaves the listener's flag set: each warm run starts with it down.
        WarmRuns.onBegin(() -> {
            keep = false;
            asked = 0;
        });
    }

    private FarRocksGameTests() {}

    /**
     * Three vessels: bare rock far past the top, rock with an iron block aboard beside it, and bare rock short of the distance. A listener
     * that says no keeps the first ({@code FarRockRemoveEvent}); without it the first goes at the next look and the other two stay.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "far_rocks")
    public static void bareRockFarPastTheWorldsTopIsRemovedAndNothingElse(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = AREA;
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-10, -10, -10), pos.offset(10, 10, 10))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            ServerSubLevel rock = vessel(space, pos, false);
            ServerSubLevel mixed = vessel(space, pos.south(6), true);
            ServerSubLevel near = vessel(space, pos.north(6), false);
            helper.assertTrue(rock != null && mixed != null && near != null, "a test vessel was not made");
            List<ServerSubLevel> all = List.of(rock, mixed, near);
            int margin = Config.ASTEROID_FAR_ROCK_GONE.get();
            double far = space.getMaxBuildHeight() + margin + 40.0;
            keep = true;
            helper.runAfterDelay(5, () -> {
                lift(rock, far);
                lift(mixed, far);
                lift(near, space.getMaxBuildHeight() + margin - 100.0);
                helper.runAfterDelay(10, () -> {
                    try {
                        helper.assertTrue(rock.logicalPose().position().y() > far - 5, "the rock was not moved up: y " + rock.logicalPose().position().y());
                        asked = 0;
                        FarRocks.sweep(space);
                        helper.assertTrue(!rock.isRemoved(), "a listener said no and the far rock was removed all the same");
                        helper.assertTrue(asked == 1, "listeners were asked about " + asked + " vessels, not the one far rock");
                        keep = false;
                        FarRocks.sweep(space);
                        helper.assertTrue(rock.isRemoved(), "bare rock " + (margin + 40) + " blocks past the top was not removed");
                        helper.assertTrue(!mixed.isRemoved(), "a vessel with an iron block aboard was removed");
                        helper.assertTrue(!near.isRemoved(), "bare rock short of the distance was removed");
                    } finally {
                        keep = false;
                        for (ServerSubLevel ship : all) {
                            if (!ship.isRemoved()) {
                                SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                            }
                        }
                    }
                    helper.succeed();
                });
            });
        });
    }

    /** Two blocks of Metallic rock at {@code pos}, the second iron if {@code mixed}, as a vessel of their own. */
    private static ServerSubLevel vessel(ServerLevel space, BlockPos pos, boolean mixed) {
        space.setBlock(pos, ModBlocks.ASTEROID_METALLIC.get().defaultBlockState(), 2);
        space.setBlock(pos.east(), mixed ? Blocks.IRON_BLOCK.defaultBlockState() : ModBlocks.ASTEROID_METALLIC.get().defaultBlockState(), 2);
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, 16, null);
        return SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(), gathered.boundingBox());
    }

    private static void lift(ServerSubLevel ship, double y) {
        Vector3d at = new Vector3d(ship.logicalPose().position());
        RigidBodyHandle.of(ship).teleport(new Vector3d(at.x, y, at.z), new Quaterniond(ship.logicalPose().orientation()));
    }
}
