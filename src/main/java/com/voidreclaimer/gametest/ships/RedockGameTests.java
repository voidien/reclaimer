package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.compat.cc.DockingClampPeripheral;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.DockingClampBlock;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A ship whose blocks go while Sable still looks for splits in it ({@code ship/ShipSaveGuard#beforeTick}). A new ship is looked through 200
 * blocks a tick, and until the look has come to them Sable takes the blocks that touched none before them for a piece broken off: docked
 * or set down by then, the empty ship was split, which ended the server. Every hull here is an H, which has such blocks whichever way it is
 * read; a straight bar has none, and docks again in the same tick without the guard. Without it each of these ends the server, not only
 * the test: break it with one test at a time.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class RedockGameTests {
    private RedockGameTests() {}

    /** How long a crash is waited for: Sable splits the empty ship in the tick after. */
    private static final int AFTER = 10;

    /** How long a hull's legs are: their ends lie two blocks and more from the bar, which joins blocks edge to edge too in Sable's look. */
    private static final int LEGS = 7;

    /**
     * Two clamps on one hull, each with a redstone block of its own: as one loses its power the other takes the hull, in the same tick when it
     * looks later in it. Handed over both ways, so that one of the two is so, whichever clamp looks first.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "redock_two_clamps")
    public static void aHullGoesFromOneClampToTheOtherWithThePower(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_960_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 10, () -> {
            Rig rig = new Rig(helper, pos, 2, true);
            rig.hull(0, 2, 1);
            boolean[] wasFree = new boolean[2];
            helper.startSequence()
                    .thenWaitUntil(rig::assertTicks)
                    .thenExecute(() -> rig.power(0, true))
                    .thenWaitUntil(() -> helper.assertTrue(rig.clamp(0).isDocked(), "the first clamp did not take the hull: " + rig.clamp(0).status()))
                    .thenExecute(() -> rig.power(1, true))
                    .thenIdle(AFTER)
                    .thenExecute(() -> rig.power(0, false))
                    .thenWaitUntil(() -> rig.assertHandedTo(1, wasFree))
                    .thenIdle(AFTER)
                    .thenExecute(() -> rig.power(0, true))
                    .thenIdle(AFTER)
                    .thenExecute(() -> rig.power(1, false))
                    .thenWaitUntil(() -> rig.assertHandedTo(0, wasFree))
                    .thenExecuteAfter(AFTER, () -> {
                        helper.assertTrue(!wasFree[0] || !wasFree[1], "neither clamp took the hull in the tick the other let it go, so this proves nothing");
                        rig.assertHolds(0, 15);
                        helper.assertTrue(rig.clamp(0).release() == DockingClampBlockEntity.Status.RELEASED, "not let go: " + rig.clamp(0).status());
                        rig.assertFree(15);
                    })
                    .thenExecute(rig::remove)
                    .thenSucceed();
        });
    }

    /** A computer that lets a vessel go and docks it in one tick, as {@code parallel.waitForAll(clamp.release, clamp.dock)} can: it is docked. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "redock_computer")
    public static void aComputerLetsAVesselGoAndDocksItInOneTick(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_960_100, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 10, () -> {
            Rig rig = new Rig(helper, pos, 1, false);
            rig.hull(0, 2, 1);
            DockingClampPeripheral lua = new DockingClampPeripheral();
            helper.startSequence()
                    .thenExecuteAfter(5, () -> helper.assertTrue("docked".equals(lua.dock(rig.clamp(0))), "the first dock: " + rig.clamp(0).status()))
                    .thenExecuteAfter(AFTER, () -> {
                        String let = lua.release(rig.clamp(0));
                        String again = lua.dock(rig.clamp(0));
                        helper.assertTrue("released".equals(let) && "docked".equals(again), "let go and docked in one tick: " + let + ", " + again);
                    })
                    .thenExecuteAfter(AFTER, () -> {
                        rig.assertHolds(0, 15);
                        helper.assertTrue("released".equals(lua.release(rig.clamp(0))), "not let go after: " + rig.clamp(0).status());
                        rig.assertFree(15);
                    })
                    .thenExecute(rig::remove)
                    .thenSucceed();
        });
    }

    /** The same fault with no clamp in it: a station set down in the tick it was assembled. Its blocks are the world's again. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "redock_station")
    public static void aStationIsSetDownInTheTickItWasAssembled(GameTestHelper helper) {
        setDown(helper, new BlockPos(1_960_200, 200, 3_000), 0, 2, 1, 0);
    }

    /** One of 381 blocks, too many for one tick's look, set down the tick after: a wait of a fixed few ticks would not do for every ship. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "redock_big_station")
    public static void aBigStationIsSetDownTheTickAfterItWasAssembled(GameTestHelper helper) {
        setDown(helper, new BlockPos(1_960_300, 200, 3_000), 4, 5, 3, 1);
    }

    /** Assembles a station with an H for a deck at {@code pos} and sets it down {@code after} ticks later. */
    private static void setDown(GameTestHelper helper, BlockPos pos, int up, int apart, int wide, int after) {
        TestAreas.inLoadedArea(helper, pos, 10, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            String name = "vr_test_" + pos.getX() + "_station";
            List<BlockPos> deck = h(pos.south(), up, apart, wide);
            var built = StationRigs.anchorStation(space.getServer(), space, pos, name, 1,
                    (level, top) -> deck.forEach(at -> level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState())));
            helper.assertTrue(built == StationAssembly.Result.ASSEMBLED, "the station: " + built);
            Runnable down = () -> {
                var result = StationAssembly.disassemble(StationRigs.anchorOf(space, name));
                helper.assertTrue(result == StationAssembly.Result.DISASSEMBLED, "set down: " + result);
                helper.runAfterDelay(AFTER, () -> {
                    helper.assertTrue(StationGameTests.shipNamed(space, name) == null, "the station is still a ship");
                    helper.assertTrue(deck.stream().allMatch(at -> space.getBlockState(at).is(Blocks.STONE)), "its deck is not the world's again");
                    AeronauticsGameTests.clearArea(space.getServer(), space, pos);
                    helper.succeed();
                });
            };
            if (after == 0) {
                down.run();
            } else {
                helper.runAfterDelay(after, down);
            }
        });
    }

    /**
     * An H lying flat, standing up {@code up} blocks either way of {@code from}: two legs {@code wide} blocks wide, their first blocks
     * {@code apart} from each other along x and {@link #LEGS} long, and a bar one block thick between their middles.
     */
    private static List<BlockPos> h(BlockPos from, int up, int apart, int wide) {
        List<BlockPos> blocks = new ArrayList<>();
        for (int y = -up; y <= up; y++) {
            for (int z = 0; z < LEGS; z++) {
                for (int x = 0; x < apart + wide; x++) {
                    if (x < wide || x >= apart || y == 0 && z == LEGS / 2) {
                        blocks.add(from.offset(x, y, z));
                    }
                }
            }
        }
        return blocks;
    }

    /** A station with a clamp, or two a block apart along x, and the H-shaped hull before them, whose bar's first block is a barrel with a diamond. */
    private static final class Rig {
        private final GameTestHelper helper;
        private final ServerLevel space;
        private final BlockPos pos;
        private final String station;
        private final String hull;

        /** {@code spread}: the clamps lie two blocks apart, each with a stone behind it. */
        Rig(GameTestHelper helper, BlockPos pos, int clamps, boolean spread) {
            this.helper = helper;
            this.space = TestPlayers.deepSpace(helper);
            this.pos = pos;
            this.station = "vr_test_" + pos.getX() + "_station";
            this.hull = "vr_test_" + pos.getX() + "_hull";
            BlockState clamp = ModBlocks.DOCKING_CLAMP.get().defaultBlockState().setValue(DockingClampBlock.FACING, Direction.SOUTH);
            var built = StationRigs.anchorStation(space.getServer(), space, pos, station, 1, (level, top) -> {
                for (int i = 0; i < clamps; i++) {
                    level.setBlockAndUpdate(top.east(2 * i).south(), clamp);
                }
                if (spread) {
                    level.setBlockAndUpdate(top.east(), Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(top.east(2), Blocks.STONE.defaultBlockState());
                }
            });
            helper.assertTrue(built == StationAssembly.Result.ASSEMBLED, "the station: " + built);
        }

        /** Builds the hull with its first leg at the first clamp, and says how many blocks it has. */
        int hull(int up, int apart, int wide) {
            List<BlockPos> blocks = h(pos.south(3), up, apart, wide);
            blocks.forEach(at -> space.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState()));
            BlockPos barrel = pos.south(3).offset(wide, 0, LEGS / 2);
            space.setBlockAndUpdate(barrel, Blocks.BARREL.defaultBlockState());
            ((BarrelBlockEntity) space.getBlockEntity(barrel)).setItem(0, new ItemStack(Items.DIAMOND));
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, blocks.getFirst(), blocks, new BoundingBox3i(blocks.getFirst(), blocks.getLast()));
            helper.assertTrue(ship != null, "no hull");
            ship.setName(hull);
            return blocks.size();
        }

        /** The clamps from the first along x. */
        DockingClampBlockEntity clamp(int which) {
            return Ships.entitiesOf(space, StationGameTests.shipNamed(space, station)).stream().filter(DockingClampBlockEntity.class::isInstance)
                    .map(DockingClampBlockEntity.class::cast).sorted(Comparator.comparingInt(clamp -> clamp.getBlockPos().getX())).toList().get(which);
        }

        void assertTicks() {
            PlotTicks.assertTicks(helper, space, "the clamps", clamp(0).getBlockPos(), clamp(1).getBlockPos());
        }

        /** Sets or takes away the redstone block at the outer side of a clamp, out of the other's reach. */
        void power(int which, boolean on) {
            BlockPos at = clamp(which).getBlockPos().relative(which == 0 ? Direction.WEST : Direction.EAST);
            space.setBlockAndUpdate(at, on ? Blocks.REDSTONE_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState());
        }

        /** For a wait: until clamp {@code which} holds the hull. Notes in {@code wasFree} when a tick ended with neither holding it. */
        void assertHandedTo(int which, boolean[] wasFree) {
            wasFree[which] |= !clamp(0).isDocked() && !clamp(1).isDocked();
            helper.assertTrue(clamp(which).isDocked(), "clamp " + which + " did not take the hull: " + clamp(which).status());
        }

        void assertHolds(int which, int size) {
            DockingClampBlockEntity clamp = clamp(which);
            helper.assertTrue(clamp.dockedBlocks().size() == size, "the clamp holds " + clamp.dockedBlocks().size() + " blocks, not " + size);
            helper.assertTrue(StationGameTests.shipNamed(space, hull) == null, "the docked hull is still a ship too");
            helper.assertTrue(clamp.dockedName().equals(hull), "its name is " + clamp.dockedName());
            assertDiamond(clamp.dockedBlocks());
        }

        void assertFree(int size) {
            ServerSubLevel ship = StationGameTests.shipNamed(space, hull);
            List<BlockPos> blocks = ship == null ? List.of() : StationAssembly.blocksOf(space, ship);
            helper.assertTrue(blocks.size() == size, "let go, the hull has " + blocks.size() + " blocks, not " + size);
            assertDiamond(blocks);
        }

        private void assertDiamond(List<BlockPos> blocks) {
            long diamonds = blocks.stream().filter(at -> space.getBlockEntity(at) instanceof BarrelBlockEntity barrel && barrel.getItem(0).is(Items.DIAMOND)).count();
            helper.assertTrue(diamonds == 1, diamonds + " of its barrels hold the diamond");
        }

        void remove() {
            for (String name : List.of(hull, station)) {
                if (StationGameTests.shipNamed(space, name) != null) {
                    StationRigs.remove(space.getServer(), space, pos, name);
                }
            }
        }
    }
}
