package com.voidreclaimer.gametest.blackholes;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoleRock;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A black hole's inner band breaks the world's own rock too ({@code blackhole/BlackHoleRock}, the owner's answer of 2026-11-14), by the
 * black hole nearest spawn. Each test's rock lies off the plane the vessel and body tests use, up and out on a bearing of its own. One
 * try is a roll, so the first test calls {@link BlackHoleRock#tear} with rolls of its own choosing, all in the tick its blocks are put
 * down, before the server's own looks can come to them; the second waits for those looks.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlackHoleRockGameTests {
    private BlackHoleRockGameTests() {}

    /**
     * Asteroid rock just inside the band's outer side breaks on a low roll, to nothing, and holds on a roll rock at the edge would break on;
     * a player's own stone beside it, rock just past the band's outer side, and rock an addon keeps stay.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theBandBreaksItsRockAndLeavesTheRest(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        Vec3 out = new Vec3(-0.5, 0.5, Math.sqrt(0.5));
        double r = hole.edge();
        BlockPos shallow = BlockPos.containing(hole.centre().add(out.scale(1.9 * r)));
        BlockPos past = BlockPos.containing(hole.centre().add(out.scale(2.1 * r)));
        BlockPos middle = BlockPos.containing(hole.centre().add(out.scale(2.0 * r)));
        double hardness = Config.BLACK_HOLE_TEAR_HARDNESS.get();
        TestAreas.inEntityTickingArea(helper, space, middle, 5, () -> {
            helper.assertTrue(distance(hole, shallow) < hole.innerBand() && distance(hole, past) > hole.innerBand(),
                    "the test's rock is not either side of the band's outer side, so this proves nothing");
            BlockPos stone = shallow.above();
            BlockPos kept = shallow.below();
            for (BlockPos pos : List.of(shallow, past, kept)) {
                space.setBlock(pos, ModBlocks.ASTEROID_SILICATE.get().defaultBlockState(), 3);
            }
            space.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
            TestEventListeners.ROCK_KEPT.add(kept);
            try {
                // A tenth of the way in, asteroid rock (twice stone's hardness) breaks one roll in twenty: at the edge, one in two.
                helper.assertFalse(BlackHoleRock.tear(space, hole, shallow, hardness, 0.3), "rock near the band's outer side broke on a roll for rock at the edge");
                helper.assertTrue(space.getBlockState(shallow).is(ModBlocks.ASTEROID_SILICATE.get()), "the rock that held is gone");
                helper.assertTrue(BlackHoleRock.tear(space, hole, shallow, hardness, 0.0), "the band's rock did not break");
                helper.assertTrue(space.getBlockState(shallow).isAir(), "the rock said to break is still there");
                helper.assertFalse(BlackHoleRock.tear(space, hole, stone, hardness, 0.0), "the band broke a player's stone");
                helper.assertFalse(BlackHoleRock.tear(space, hole, past, hardness, 0.0), "the band broke rock past its outer side");
                helper.assertFalse(BlackHoleRock.tear(space, hole, kept, hardness, 0.0), "the band broke rock an addon kept");
                helper.assertTrue(space.getBlockState(stone).is(Blocks.STONE) && space.getBlockState(past).is(ModBlocks.ASTEROID_SILICATE.get())
                        && space.getBlockState(kept).is(ModBlocks.ASTEROID_SILICATE.get()), "a block the band left is gone");
                List<ItemEntity> dropped = space.getEntitiesOfClass(ItemEntity.class, new AABB(shallow).inflate(3));
                helper.assertTrue(dropped.isEmpty(), "the torn rock dropped " + dropped);
            } finally {
                TestEventListeners.ROCK_KEPT.remove(kept);
                for (BlockPos pos : List.of(shallow, past, kept, stone)) {
                    space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
            }
            helper.succeed();
        });
    }

    /** Through the server's own looks: with a body in the black hole's reach, a lump of asteroid rock in the band wears away. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theServersLooksWearRockInTheBand(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        Vec3 out = new Vec3(0.5, 0.5, Math.sqrt(0.5));
        BlockPos middle = BlockPos.containing(hole.centre().add(out.scale(1.3 * hole.edge())));
        // Its 3 x 3 chunks are held, so none of the lump lies in a chunk that unloads and comes back as the generator made it.
        TestAreas.inEntityTickingArea(helper, space, middle, 3, () -> {
            List<BlockPos> lump = BlockPos.betweenClosedStream(middle.offset(-2, -2, -2), middle.offset(2, 2, 2)).map(BlockPos::immutable).toList();
            lump.forEach(pos -> space.setBlock(pos, ModBlocks.ASTEROID_SILICATE.get().defaultBlockState(), 3));
            Vec3 watcher = hole.centre().add(out.scale(-3.0 * hole.edge()));
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, watcher.x, watcher.y, watcher.z);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(lump.stream().anyMatch(pos -> space.getBlockState(pos).isAir()),
                            "the band's looks broke none of the lump's rock"))
                    .thenExecute(() -> {
                        TestPlayers.remove(player);
                        lump.forEach(pos -> space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3));
                    })
                    .thenSucceed();
        });
    }

    private static double distance(BlackHoles.Hole hole, BlockPos pos) {
        return Vec3.atCenterOf(pos).distanceTo(hole.centre());
    }

    private static BlackHoles.Hole hole(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        return hole;
    }
}
