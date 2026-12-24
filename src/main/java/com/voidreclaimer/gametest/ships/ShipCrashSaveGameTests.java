package com.voidreclaimer.gametest.ships;

import static com.voidreclaimer.gametest.ships.AeronauticsGameTests.command;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.ShipWrites;
import com.voidreclaimer.link.WorldWrites;
import com.voidreclaimer.railgun.CargoCrate;
import com.voidreclaimer.railgun.RailgunFlights;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.simulated_team.simulated.util.SimAssemblyHelper;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

/** What a crash leaves of a ship made or taken apart since the last save ({@code link/ShipWrites}; Aeronautics suite, restart pairs). */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class ShipCrashSaveGameTests {
    private static final BlockPos MADE = new BlockPos(1_841_000, 200, 3_000);
    /** As {@link #MADE}, but its chunk is left as the game had it: on the disk with the blocks still in it. */
    private static final BlockPos MADE_TOO = new BlockPos(1_841_000, 200, 4_000);
    private static final BlockPos APART = new BlockPos(1_841_480, 200, 3_000);
    private static final BlockPos TURNING = new BlockPos(1_841_960, 200, 4_000);
    private static final BlockPos LOADED = new BlockPos(1_841_480, 200, 4_000);
    /** In the chunk of {@link #LOADED}, for a frame hung after the save that is not the ship's. */
    private static final BlockPos BESIDE = LOADED.offset(5, 0, 6);
    /** How fast the loaded ship rises, in blocks a second: far enough from where the save has it to tell, and still in its chunk. */
    private static final double RISE = 0.2;
    private static final BlockPos STOWED = new BlockPos(1_841_000, 200, 5_000);
    /** In the chunk of {@link #STOWED}. */
    private static final BlockPos LANDED = STOWED.offset(5, 0, 5);
    private static final BlockPos KEPT = new BlockPos(1_841_960, 200, 3_000);
    /** Far enough from {@link #KEPT} that building here does not load the ship there. */
    private static final BlockPos LATER = new BlockPos(1_843_960, 200, 3_000);

    private ShipCrashSaveGameTests() {}

    /** A bar of three stones with a chest of eight diamonds on it, on the disk as blocks. */
    private static void bar(ServerLevel level, BlockPos pos) {
        for (int x = -1; x <= 1; x++) {
            level.setBlock(pos.offset(x, 0, 0), Blocks.STONE.defaultBlockState(), 3);
        }
        level.setBlock(pos.above(), Blocks.CHEST.defaultBlockState(), 3);
        ((Container) level.getBlockEntity(pos.above())).setItem(0, new ItemStack(Items.DIAMOND, 8));
        hang(level, pos, pos);
    }

    /** Hangs an item frame on the north side of {@code block}, for {@link #frames} of the place {@code site}. */
    static void hang(ServerLevel level, BlockPos block, BlockPos site) {
        ItemFrame frame = new ItemFrame(level, block.north(), Direction.NORTH);
        frame.addTag(tag(site));
        level.addFreshEntity(frame);
    }

    private static String tag(BlockPos site) {
        return "crash_frame_" + site.getX() + "_" + site.getZ();
    }

    /** How many of the item frames hung for {@code site} are in {@code level}, on ships or not. */
    static int frames(ServerLevel level, BlockPos site) {
        int found = 0;
        for (Entity entity : level.getAllEntities()) {
            found += entity.getTags().contains(tag(site)) && !entity.isRemoved() ? 1 : 0;
        }
        return found;
    }

    private static int diamonds(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof Container box ? box.countItem(Items.DIAMOND) : 0;
    }

    /** Where the diamonds are: aboard ships near {@code pos}, and in the world there. */
    private static int[] found(ServerLevel level, BlockPos pos) {
        int aboard = 0;
        for (ServerSubLevel ship : SubLevelContainer.getContainer(level).getAllSubLevels()) {
            var at = ship.logicalPose().position();
            if (!ship.isRemoved() && pos.distToCenterSqr(at.x(), at.y(), at.z()) < 32 * 32) {
                aboard += StationAssembly.blocksOf(level, ship).stream().mapToInt(block -> diamonds(level, block)).sum();
            }
        }
        return new int[] {aboard, diamonds(level, pos.above())};
    }

    private static void assemble(ServerLevel level, BlockPos pos) {
        command(level.getServer(), level, pos, "sable assemble connected " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
    }

    /**
     * A crash some seconds after two ships were put together, before the level's next save: each is there, with what it holds, and once. The
     * chunk of the one is on the disk without the blocks by then, so the ship must be written; that of the other is not, so the chunk must.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aShipJustPutTogetherOutlivesACrashBeforeRestart(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, MADE, 3, () -> TestAreas.inLoadedArea(helper, MADE_TOO, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            bar(level, MADE);
            bar(level, MADE_TOO);
            level.getServer().saveEverything(true, true, true);
            assemble(level, MADE);
            assemble(level, MADE_TOO);
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> {
                        for (BlockPos pos : new BlockPos[] {MADE, MADE_TOO}) {
                            int[] found = found(level, pos);
                            helper.assertTrue(found[0] == 8 && found[1] == 0, "not put together: " + found[0] + " aboard, " + found[1] + " in the world");
                            helper.assertTrue(frames(level, pos) == 1, "the item frame did not come aboard");
                        }
                    })
                    // The game writes a changed chunk ten seconds of the clock after its last write, which a test's fast ticks never reach.
                    .thenExecute(() -> helper.assertTrue(WorldWrites.chunks(level, ChunkPos.rangeClosed(new ChunkPos(MADE), 1).toList()),
                            "the world's side is not written"))
                    .thenExecute(RestartTests::crash);
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aShipJustPutTogetherOutlivesACrashAfterRestart(GameTestHelper helper) {
        after(helper, MADE, () -> after(helper, MADE_TOO, helper::succeed));
    }

    /** A crash just after a ship was set down as blocks, its chunks not written since: the blocks are there, and the ship is not. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aShipJustTakenApartOutlivesACrashBeforeRestart(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, APART, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            bar(level, APART);
            assemble(level, APART);
            helper.startSequence()
                    // Past the write the assembly made (ShipWrites), so the set-down's own comes at once.
                    .thenIdle(ShipWrites.GAP + 5)
                    .thenExecute(() -> {
                        helper.assertTrue(found(level, APART)[0] == 8, "not put together");
                        level.getServer().saveEverything(true, true, true);
                        ServerSubLevel ship = ship(level, APART);
                        BlockPos stone = StationAssembly.blocksOf(level, ship).stream().filter(pos -> diamonds(level, pos) > 0).findFirst().orElseThrow();
                        SimAssemblyHelper.disassembleSubLevel(level, ship, stone, APART.above(), Rotation.NONE, true);
                    })
                    .thenIdle(5)
                    .thenExecute(() -> {
                        int[] found = found(level, APART);
                        helper.assertTrue(found[0] == 0 && found[1] == 8, "not taken apart: " + found[0] + " aboard, " + found[1] + " in the world");
                        helper.assertTrue(frames(level, APART) == 1, "the item frame is not in the world");
                    })
                    .thenExecute(RestartTests::crash);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aShipJustTakenApartOutlivesACrashAfterRestart(GameTestHelper helper) {
        after(helper, APART, helper::succeed);
    }

    /** A ship on the disk keeps its plot through a crash: one made after it, while the first is not loaded, does not get the same. */
    @GameTest(template = "empty", timeoutTicks = 2400)
    public static void aShipsPlotOutlivesACrashBeforeRestart(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, KEPT, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            bar(level, KEPT);
            assemble(level, KEPT);
            // Let go and written once more: a level's data says which chunks are forced, and that would load the ship too soon after the crash.
            helper.startSequence()
                    .thenIdle(ShipWrites.GAP + 5)
                    .thenExecute(() -> level.setChunkForced(KEPT.getX() >> 4, KEPT.getZ() >> 4, false))
                    .thenWaitUntil(() -> helper.assertTrue(SubLevelContainer.getContainer(level).getAllSubLevels().isEmpty(), "the ship is still loaded"))
                    .thenIdle(ShipWrites.ROLL + 5)
                    .thenExecute(RestartTests::crash);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aShipsPlotOutlivesACrashAfterRestart(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, LATER, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            helper.assertTrue(found(level, KEPT)[0] == 0, "the first ship is loaded already, so this shows nothing");
            bar(level, LATER);
            assemble(level, LATER);
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> helper.assertTrue(found(level, LATER)[0] == 8, "the second ship is not put together"))
                    .thenExecute(() -> after(helper, KEPT, helper::succeed));
        });
    }

    /** A propeller or a crane that runs is no block of its ship but an entity: another ship's write must not leave it out. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void whatTurnsOnAShipOutlivesACrashBeforeRestart(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, TURNING, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            // Without a motor the bearing sets its block down again a tick later.
            level.setBlock(TURNING, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING, Direction.UP), 3);
            level.setBlock(TURNING.above(), AllBlocks.MECHANICAL_BEARING.getDefaultState().setValue(BlockStateProperties.FACING, Direction.UP), 3);
            level.setBlock(TURNING.above(2), Blocks.GOLD_BLOCK.defaultBlockState(), 3);
            assemble(level, TURNING);
            helper.startSequence()
                    .thenIdle(ShipWrites.GAP + 5)
                    .thenExecute(() -> {
                        MechanicalBearingBlockEntity bearing = bearing(level);
                        // Saved with the block on the ship, and turned since.
                        bearing.disassemble();
                        assertGold(helper, level, 1, 0);
                        level.getServer().saveEverything(true, true, true);
                        bearing.assemble();
                        bar(level, TURNING.east(24));
                        assemble(level, TURNING.east(24));
                    })
                    .thenIdle(30)
                    .thenExecute(() -> assertGold(helper, level, 0, 1))
                    .thenExecute(RestartTests::crash);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void whatTurnsOnAShipOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        after(helper, TURNING.east(24), () -> {
            level.setChunkForced(TURNING.getX() >> 4, TURNING.getZ() >> 4, true);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(level.isPositionEntityTicking(TURNING), "the place is not up yet"))
                    .thenIdle(60)
                    .thenExecute(() -> assertGold(helper, level, 0, 1))
                    .thenSucceed();
        });
    }

    private static MechanicalBearingBlockEntity bearing(ServerLevel level) {
        for (ServerSubLevel ship : SubLevelContainer.getContainer(level).getAllSubLevels()) {
            for (BlockPos pos : StationAssembly.blocksOf(level, ship)) {
                if (level.getBlockEntity(pos) instanceof MechanicalBearingBlockEntity bearing) {
                    return bearing;
                }
            }
        }
        throw new net.minecraft.gametest.framework.GameTestAssertException("no bearing on a ship");
    }

    private static void assertGold(GameTestHelper helper, ServerLevel level, int still, int turning) {
        int[] gold = gold(level);
        helper.assertTrue(gold[0] == still && gold[1] == turning, "the block on the bearing: " + gold[0] + " on ships, " + gold[1] + " turning, not " + still + " and " + turning);
    }

    /** The gold blocks on ships, and those in running contraptions. */
    private static int[] gold(ServerLevel level) {
        int still = 0, turning = 0;
        for (ServerSubLevel ship : SubLevelContainer.getContainer(level).getAllSubLevels()) {
            still += ship.isRemoved() ? 0 : (int) StationAssembly.blocksOf(level, ship).stream().filter(pos -> level.getBlockState(pos).is(Blocks.GOLD_BLOCK)).count();
        }
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof AbstractContraptionEntity running && !running.isRemoved()) {
                turning += (int) running.getContraption().getBlocks().values().stream().filter(block -> block.state().is(Blocks.GOLD_BLOCK)).count();
            }
        }
        return new int[] {still, turning};
    }

    /**
     * Cargo a pipe or a drone put aboard, out of a chest whose chunk was written since: a crash a while later finds it aboard. So it is for
     * all else that is written with the ships: an item frame hung in the world, and the ship's speed for where it is now.
     */
    @GameTest(template = "empty", timeoutTicks = 2400)
    public static void cargoPutAboardOutlivesACrashBeforeRestart(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, LOADED, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            bar(level, LOADED);
            ((Container) level.getBlockEntity(LOADED.above())).clearContent();
            assemble(level, LOADED);
            level.setBlock(BESIDE, Blocks.STONE.defaultBlockState(), 3);
            helper.startSequence()
                    .thenIdle(ShipWrites.GAP + 5)
                    .thenExecute(() -> {
                        level.getServer().saveEverything(true, true, true);
                        ServerSubLevel ship = ship(level, LOADED);
                        stow(level, ship);
                        RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new Vector3d(0.0, RISE, 0.0), new Vector3d());
                        hang(level, BESIDE, BESIDE);
                    })
                    .thenIdle(ShipWrites.ROLL + 5)
                    .thenExecute(() -> {
                        helper.assertTrue(found(level, LOADED)[0] == 8, "the cargo is not aboard");
                        helper.assertTrue(ship(level, LOADED).logicalPose().position().y() > LOADED.getY() + 3, "the ship does not rise");
                    })
                    .thenExecute(RestartTests::crash);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void cargoPutAboardOutlivesACrashAfterRestart(GameTestHelper helper) {
        after(helper, LOADED, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            helper.assertTrue(frames(level, BESIDE) == 1, "item frames in the world beside it: " + frames(level, BESIDE));
            double rise = RigidBodyHandle.of(ship(level, LOADED)).getLinearVelocity(new Vector3d()).y();
            // Sable alone wakes it with 90% of its speed.
            helper.assertTrue(Math.abs(rise - RISE) < 0.05 * RISE, "it rose at " + RISE + " and woke at " + rise);
            helper.succeed();
        });
    }

    /**
     * The last player near a ship puts something in its chest and leaves: the ship is unloaded, and no other is there to have it written.
     * A railgun's crate that came down meanwhile is on the disk with that write, so its flight ends there and does not bring it again.
     */
    @GameTest(template = "empty", timeoutTicks = 2400)
    public static void cargoOnAShipLeftBehindOutlivesACrashBeforeRestart(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, STOWED, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            bar(level, STOWED);
            ((Container) level.getBlockEntity(STOWED.above())).clearContent();
            assemble(level, STOWED);
            helper.startSequence()
                    .thenIdle(ShipWrites.GAP + 5)
                    .thenExecute(() -> {
                        level.getServer().saveEverything(true, true, true);
                        stow(level, ship(level, STOWED));
                        RailgunFlights.spill(level, LANDED, Vec3.atCenterOf(LANDED),
                                List.of((CompoundTag) new ItemStack(Items.IRON_INGOT, 5).save(level.registryAccess())));
                        level.setChunkForced(STOWED.getX() >> 4, STOWED.getZ() >> 4, false);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(SubLevelContainer.getContainer(level).getAllSubLevels().isEmpty(), "a ship is still loaded"))
                    .thenIdle(ShipWrites.ROLL + 5)
                    .thenExecute(() -> helper.assertTrue(RailgunFlights.of(level).isEmpty(), "the flight that is over is still listed: " + RailgunFlights.of(level)))
                    .thenExecute(RestartTests::crash);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void cargoOnAShipLeftBehindOutlivesACrashAfterRestart(GameTestHelper helper) {
        after(helper, STOWED, () -> {
            helper.assertTrue(crates(TestPlayers.deepSpace(helper)) == 1, "crates down: " + crates(TestPlayers.deepSpace(helper)));
            helper.succeed();
        });
    }

    private static ServerSubLevel ship(ServerLevel level, BlockPos pos) {
        return SubLevelContainer.getContainer(level).getAllSubLevels().stream().filter(ship -> !ship.isRemoved()
                && pos.distToCenterSqr(ship.logicalPose().position().x(), ship.logicalPose().position().y(), ship.logicalPose().position().z()) < 32 * 32)
                .findFirst().orElseThrow();
    }

    /** Puts eight diamonds in the chest aboard. */
    private static void stow(ServerLevel level, ServerSubLevel ship) {
        BlockPos chest = StationAssembly.blocksOf(level, ship).stream().filter(pos -> level.getBlockEntity(pos) instanceof Container).findFirst().orElseThrow();
        ((Container) level.getBlockEntity(chest)).setItem(0, new ItemStack(Items.DIAMOND, 8));
    }

    private static int crates(ServerLevel level) {
        return level.getEntitiesOfClass(CargoCrate.class, new AABB(LANDED).inflate(16)).size();
    }

    private static void after(GameTestHelper helper, BlockPos pos, Runnable then) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(level.isPositionEntityTicking(pos), "the place is not up yet"))
                .thenIdle(60)
                .thenExecute(() -> {
                    int[] found = found(level, pos);
                    helper.assertTrue(found[0] + found[1] == 8, "of 8 diamonds, " + found[0] + " are aboard a ship and " + found[1] + " in the world");
                    helper.assertTrue(frames(level, pos) == 1, "item frames: " + frames(level, pos));
                    then.run();
                });
    }
}
