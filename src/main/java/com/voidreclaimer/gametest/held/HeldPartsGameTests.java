package com.voidreclaimer.gametest.held;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.BodyBoxes;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.space.hold.TurnedSweep;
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
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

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

    /** The near-blocks test's own scenes, laid as the first test's are. */
    private static final BlockPos NEAR_EAST = new BlockPos(722_008, 120, 3_016);
    private static final BlockPos NEAR_WEST = new BlockPos(-722_008, 120, -3_016);

    private HeldPartsGameTests() {}

    /**
     * A parked big body's sweep reads only the blocks near its own boxes ({@code Holds.partsNear}; n1210r-idea-held-client-worst), not
     * every block of the one box around them all: what it reads is that list in the same order with parts left out, every part within
     * {@code Holds.SWEEP_NEAR} and the move of a box is kept, and the sweep among it gives the same answer as among them all, for a long
     * body lying turned across a scene of many shapes (fences that stand out of their cells among them), still, falling and moving fast.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aBigBodysSweepReadsTheBlocksNearItsBoxesAndMovesAlike(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, NEAR_EAST, 2, () -> TestAreas.inLoadedArea(helper, NEAR_WEST, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            List<Vec3> moves = List.of(Vec3.ZERO, new Vec3(0.0, -0.08, 0.0), new Vec3(0.3, -0.2, 0.5), new Vec3(-1.2, 0.4, 0.9));
            int fewer = 0;
            int swept = 0;
            int stopped = 0;
            for (BlockPos spot : List.of(NEAR_EAST, NEAR_WEST)) {
                lay(space, spot, new Random(spot.asLong()));
                for (double lift : new double[] {-6.3, 0.45, 9.7}) {
                    List<BodyBoxes.Box> body = longBody(Vec3.atCenterOf(spot).add(0.0, lift, 0.0));
                    for (Vec3 move : moves) {
                        AABB reach = TurnedSweep.reach(bounds(body), move, 0.0);
                        List<AABB> all = Holds.parts(space, reach);
                        List<AABB> near = Holds.partsNear(space, body, move);
                        String what = "a body " + lift + " over " + spot + " moving " + move;
                        int at = 0;
                        for (AABB part : all) {
                            if (at < near.size() && near.get(at).equals(part)) {
                                at++;
                            } else if (nearABox(part, body, Holds.SWEEP_NEAR + move.length())) {
                                helper.fail(what + " left out " + part + ", near one of its boxes");
                                return;
                            }
                        }
                        if (at != near.size()) {
                            helper.fail(what + " read " + near.get(at) + " out of the reach's order, or not in it");
                            return;
                        }
                        if (near.size() < all.size()) {
                            fewer++;
                        }
                        Vec3 up = new Vec3(0.0, 1.0, 0.0);
                        TurnedSweep.Swept expected = TurnedSweep.sweep(up, body, all, List.of(), move);
                        TurnedSweep.Swept got = TurnedSweep.sweep(up, body, near, List.of(), move);
                        if (!expected.equals(got)) {
                            helper.fail(what + " swept to " + got + " among the near blocks, " + expected + " among them all");
                            return;
                        }
                        swept++;
                        if (move.lengthSqr() > 0.0 && !expected.move().equals(move)) {
                            stopped++;
                        }
                    }
                }
            }
            helper.assertTrue(fewer >= swept / 2, "the long body read fewer parts than the box round it holds in most sweeps (" + fewer + " of " + swept + ")");
            helper.assertTrue(stopped > 0, "a sweep met the scene's blocks (none of " + swept + " did)");
            VoidReclaimer.LOGGER.info("HeldPartsGameTests: {} sweeps alike, {} of them reading fewer parts, {} stopped by blocks", swept, fewer, stopped);
            helper.succeed();
        }));
    }

    /** Seven boxes in a row 21 blocks long, the row turned 35 degrees about the up and each box tipped a little, as a long body lies. */
    private static List<BodyBoxes.Box> longBody(Vec3 middle) {
        List<BodyBoxes.Box> body = new ArrayList<>();
        Quaterniond row = new Quaterniond().rotateY(Math.toRadians(35.0));
        for (int i = -3; i <= 3; i++) {
            Vector3d along = row.transform(new Vector3d(i * 3.0, 0.0, 0.0));
            Quaterniond turn = new Quaterniond(row).rotateZ(Math.toRadians(i * 4.0));
            body.add(new BodyBoxes.Box("box" + i, new Vector3d(middle.x + along.x, middle.y + along.y, middle.z + along.z),
                    new Vector3d(1.6, 1.1 + 0.2 * Math.abs(i), 0.9), turn));
        }
        return body;
    }

    private static AABB bounds(List<BodyBoxes.Box> body) {
        AABB out = body.get(0).bounds();
        for (BodyBoxes.Box box : body) {
            out = out.minmax(box.bounds());
        }
        return out;
    }

    private static boolean nearABox(AABB part, List<BodyBoxes.Box> body, double margin) {
        for (BodyBoxes.Box box : body) {
            if (box.bounds().inflate(margin).intersects(part)) {
                return true;
            }
        }
        return false;
    }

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
