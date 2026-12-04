package com.voidreclaimer.gametest.held;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.space.hold.Holds;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The solid parts a held body's sweep reads ({@code Holds.parts}; n1201e-perf-held-client-tick): read from each chunk looked up once,
 * with sections of only air passed over whole, they are exactly what reading every block by {@code Level.getBlockState} gave, part for
 * part and in the same order, on both sides of the origin and across chunk and section edges.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HeldPartsGameTests {
    /** A block 4 in from a chunk's west and north edges: the scene's 24 blocks across span two chunks along x and three along z. */
    private static final BlockPos EAST = new BlockPos(720_008, 120, 3_016);
    private static final BlockPos WEST = new BlockPos(-720_008, 120, -3_016);
    /** The scene's reach from its spot: 12 blocks each way across, 20 down and 51 up, over sections 6 to 10. */
    private static final int ACROSS = 12;
    private static final int DOWN = 20;
    private static final int UP = 51;
    /** The section from y 128 to 143 is left all air; the others are a tenth full. */
    private static final int AIR_FROM = 128;
    private static final int AIR_TO = 143;
    /**
     * And the spot's own chunk's section from y 144 to 159 is a pocket of air, with blocks in the next section along z: a read that passes
     * over the pocket must pick up again at the very next block.
     */
    private static final int POCKET_FROM = 144;

    private HeldPartsGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theSweepsBlocksAreEveryBlocksPartsInOrder(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, EAST, 2, () -> TestAreas.inLoadedArea(helper, WEST, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            int checked = 0;
            for (BlockPos spot : List.of(EAST, WEST)) {
                lay(space, spot, new Random(spot.asLong()));
                AABB whole = new AABB(spot.getX() - ACROSS, spot.getY() - DOWN, spot.getZ() - ACROSS, spot.getX() + ACROSS, spot.getY() + UP,
                        spot.getZ() + ACROSS);
                List<AABB> reaches = List.of(
                        whole,
                        // Fractional, across a chunk's edge and the air section's top and bottom.
                        whole.deflate(3.3, 7.6, 2.45).move(0.7, 0.0, -0.2),
                        // Inside the air section only: nothing.
                        new AABB(spot.getX() - 5.5, AIR_FROM + 0.2, spot.getZ() - 6.1, spot.getX() + 7.9, AIR_TO + 0.9, spot.getZ() + 4.4),
                        // From under the build floor to over its top, in a column 3 blocks across: clipped as before.
                        new AABB(spot.getX() - 1.5, space.getMinBuildHeight() - 9.0, spot.getZ() - 1.5, spot.getX() + 1.5, space.getMaxBuildHeight() + 9.0,
                                spot.getZ() + 1.5),
                        // A point in the scene, and a thin box far over it.
                        new AABB(spot.getX() + 0.5, spot.getY() + 0.5, spot.getZ() + 0.5, spot.getX() + 0.5, spot.getY() + 0.5, spot.getZ() + 0.5),
                        new AABB(spot.getX(), 300.2, spot.getZ(), spot.getX() + 2.0, 300.7, spot.getZ() + 2.0));
                for (AABB reach : reaches) {
                    List<AABB> expected = byEveryBlock(space, reach);
                    List<AABB> got = Holds.parts(space, reach);
                    if (!expected.equals(got)) {
                        int at = 0;
                        while (at < Math.min(expected.size(), got.size()) && expected.get(at).equals(got.get(at))) {
                            at++;
                        }
                        helper.fail("the sweep's parts in " + reach + " differ from every block's: " + got.size() + " against " + expected.size()
                                + ", first at " + at + ": " + (at < got.size() ? got.get(at) : "none") + " against "
                                + (at < expected.size() ? expected.get(at) : "none"));
                        return;
                    }
                    checked += expected.size();
                }
                helper.assertTrue(byEveryBlock(space, reaches.get(0)).size() > 1_000, "the scene at " + spot + " has its blocks");
                helper.assertTrue(byEveryBlock(space, reaches.get(2)).isEmpty(), "the air section at " + spot + " holds nothing");
                helper.assertTrue(space.getChunkAt(spot).getSection(space.getSectionIndex(POCKET_FROM)).hasOnlyAir(), "the pocket at " + spot + " is air");
                helper.assertFalse(space.getChunkAt(spot.offset(0, 0, 16)).getSection(space.getSectionIndex(POCKET_FROM)).hasOnlyAir(),
                        "the section past the pocket at " + spot + " has blocks");
            }
            VoidReclaimer.LOGGER.info("HeldPartsGameTests: {} parts read alike", checked);
            helper.succeed();
        }));
    }

    /** {@code Holds.parts} as it read before: every block by {@code Level.getBlockState}, each shape's boxes by {@code toAabbs}, moved. */
    private static List<AABB> byEveryBlock(ServerLevel level, AABB reach) {
        List<AABB> out = new ArrayList<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int x0 = Mth.floor(reach.minX), x1 = Mth.floor(reach.maxX);
        int y0 = Math.max(level.getMinBuildHeight(), Mth.floor(reach.minY)), y1 = Math.min(level.getMaxBuildHeight() - 1, Mth.floor(reach.maxY));
        int z0 = Mth.floor(reach.minZ), z1 = Mth.floor(reach.maxZ);
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    pos.set(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir()) {
                        continue;
                    }
                    VoxelShape shape = state.getCollisionShape(level, pos);
                    for (AABB part : shape.toAabbs()) {
                        out.add(part.move(x, y, z));
                    }
                }
            }
        }
        return out;
    }

    /** Clears the scene round {@code spot} and lays a tenth of it with blocks of many shapes, leaving the air section and the pocket empty. */
    private static void lay(ServerLevel level, BlockPos spot, Random random) {
        BlockState[] kinds = {
                Blocks.STONE.defaultBlockState(),
                Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM),
                Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP),
                Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST),
                Blocks.OAK_FENCE.defaultBlockState(),
                Blocks.IRON_BARS.defaultBlockState(),
                Blocks.CHAIN.defaultBlockState(),
                Blocks.LANTERN.defaultBlockState(),
                Blocks.HOPPER.defaultBlockState(),
                Blocks.COBWEB.defaultBlockState(),
                Blocks.SHORT_GRASS.defaultBlockState(),
                Blocks.SNOW.defaultBlockState(),
                Blocks.ANVIL.defaultBlockState(),
        };
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -ACROSS - 2; x <= ACROSS + 2; x++) {
            for (int y = -DOWN - 2; y <= UP + 2; y++) {
                for (int z = -ACROSS - 2; z <= ACROSS + 2; z++) {
                    pos.set(spot.getX() + x, spot.getY() + y, spot.getZ() + z);
                    boolean air = pos.getY() >= AIR_FROM && pos.getY() <= AIR_TO || random.nextInt(10) != 0;
                    BlockState state = air ? Blocks.AIR.defaultBlockState() : kinds[random.nextInt(kinds.length)];
                    if (level.getBlockState(pos) != state) {
                        level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    }
                }
            }
        }
        // The pocket: the whole section of the spot's chunk, out to its edges past the scene.
        int x0 = spot.getX() & ~15;
        int z0 = spot.getZ() & ~15;
        for (int x = x0; x < x0 + 16; x++) {
            for (int y = POCKET_FROM; y < POCKET_FROM + 16; y++) {
                for (int z = z0; z < z0 + 16; z++) {
                    pos.set(x, y, z);
                    if (!level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    }
                }
            }
        }
    }
}
