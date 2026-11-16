package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.MagClampBlock;
import com.voidreclaimer.ship.MagClampBlockEntity;
import com.voidreclaimer.ship.MagClampBlockEntity.Status;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.motion.ShipHistory;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Mag Clamp (`docs/design/ships-and-stations.md`, "Mag Clamp"; the owner's picks of 2026-11-16, the Antenna and Mag Clamp page). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MagClampGameTests {
    private static final BlockPos AREA = new BlockPos(3_400, 230, 3_500);

    private static final BlockPos RESTART_SPOT = new BlockPos(391_000, 200, 3_000);
    private static final java.util.UUID RESTART_HOLDER = new java.util.UUID(1L, 41L);
    private static final String HOLDER_SHIP = "vr_test_mag_clamp";
    private static final String HELD_SHIP = "vr_test_mag_held";

    private MagClampGameTests() {}

    /**
     * A clamp built into a small ship, its face east: with nothing at its face it locks to nothing. Another ship placed against its face is
     * locked to once a computer turns the clamp on, held fast where it lay, and comes along when the clamp's ship is pushed. Turned off,
     * the clamp lets go, and the clamp's ship leaves the other behind.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "mag_clamp")
    public static void aMagClampLocksAnotherShipAndLetsItGo(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = AREA;
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-8, -8, -8), pos.offset(8, 8, 8))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            space.setBlock(pos, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            space.setBlock(pos.east(), ModBlocks.MAG_CLAMP.get().defaultBlockState().setValue(MagClampBlock.FACING, Direction.EAST), 2);
            ServerSubLevel ship = assemble(space, pos);
            helper.assertTrue(ship != null, "the clamp's ship was not made");
            MagClampBlockEntity clamp = clampOf(space, ship);
            helper.assertTrue(clamp != null, "no clamp aboard the ship");
            Status nothing = clamp.lock();
            helper.assertTrue(nothing == Status.NOTHING_THERE && !clamp.isLocked(), "locking with nothing at the face: " + nothing);
            // The other ship, two blocks long, against the clamp's face: made after the clamp's ship, so that one doesn't take it in.
            space.setBlock(pos.offset(2, 0, 0), Blocks.IRON_BLOCK.defaultBlockState(), 2);
            space.setBlock(pos.offset(3, 0, 0), Blocks.IRON_BLOCK.defaultBlockState(), 2);
            ServerSubLevel other = assemble(space, pos.offset(2, 0, 0));
            helper.assertTrue(other != null && other != ship, "the other ship was not made");
            clamp.setComputerOn(true);
            helper.runAfterDelay(12, () -> {
                helper.assertTrue(clamp.isLocked() && other.getUniqueId().equals(clamp.held()) && clamp.status() == Status.LOCKED,
                        "turned on, the clamp did not lock to the other ship: " + clamp.status());
                helper.assertTrue(clamp.jointHolds(), "no joint holds the other ship");
                // Saved and loaded, it holds the same ship: a clamp still on would lock again by touch after a restart, which hides a hold
                // that was never saved.
                MagClampBlockEntity copy = new MagClampBlockEntity(clamp.getBlockPos(), clamp.getBlockState());
                copy.loadWithComponents(clamp.saveWithoutMetadata(space.registryAccess()), space.registryAccess());
                helper.assertTrue(other.getUniqueId().equals(copy.held()) && copy.status() == Status.LOCKED && copy.computerOn(),
                        "saved and loaded, the clamp holds " + copy.held() + " (" + copy.status() + ", computer on " + copy.computerOn() + ")");
                Vec3 heldAt = onShip(ship, other);
                ShipSpeed.set(ship, new Vec3(0.0, 0.0, 20.0));
                Vec3 otherFrom = ShipHistory.centreOfMass(other);
                helper.runAfterDelay(20, () -> {
                    Vec3 carried = onShip(ship, other);
                    double moved = ShipHistory.centreOfMass(other).subtract(otherFrom).z;
                    String seen = String.format(Locale.ROOT, "the other ship moved %.2f blocks south; on the clamp's ship it is %.3f blocks from where it was locked",
                            moved, carried.distanceTo(heldAt));
                    VoidReclaimer.LOGGER.info("MAG CLAMP held: {}", seen);
                    helper.assertTrue(carried.distanceTo(heldAt) < 0.25 && moved > 0.3, "the other ship was not carried: " + seen);
                    clamp.setComputerOn(false);
                    helper.runAfterDelay(12, () -> {
                        helper.assertTrue(!clamp.isLocked() && !clamp.jointHolds() && clamp.status() == Status.RELEASED, "turned off: " + clamp.status());
                        helper.assertTrue(!other.isRemoved(), "the ship let go is gone");
                        ShipSpeed.set(ship, new Vec3(0.0, 0.0, -8.0));
                        helper.runAfterDelay(20, () -> {
                            double apart = onShip(ship, other).distanceTo(heldAt);
                            VoidReclaimer.LOGGER.info("MAG CLAMP let go: the other ship is {} blocks from where it was locked", String.format(Locale.ROOT, "%.2f", apart));
                            helper.assertTrue(apart > 0.5, "the ship let go still follows: " + apart + " blocks off");
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /** A held ship removed for good (by a command or an addon, not only unloaded) is let go as lost, and its clamp holds nothing. */
    @GameTest(template = "empty", timeoutTicks = 120, batch = "mag_clamp")
    public static void aMagClampLetsAShipRemovedForGoodGoAsLost(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        lockedPair(helper, space, AREA.offset(40, 0, 0), (ship, other, clamp) -> {
            SubLevelContainer.getContainer(space).removeSubLevel(other, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
            helper.runAfterDelay(12, () -> {
                helper.assertTrue(!clamp.isLocked() && !clamp.jointHolds() && clamp.status() == Status.LOST,
                        "the held ship was removed, yet the clamp: " + clamp.status() + (clamp.isLocked() ? ", still holding it" : ""));
                helper.succeed();
            });
        });
    }

    /** A clamp broken while it holds a ship lets it go: no joint is left behind to hold two ships with nothing between them. */
    @GameTest(template = "empty", timeoutTicks = 120, batch = "mag_clamp")
    public static void aBrokenMagClampLetsItsShipGo(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        lockedPair(helper, space, AREA.offset(80, 0, 0), (ship, other, clamp) -> {
            space.destroyBlock(clamp.getBlockPos(), false);
            helper.assertTrue(clamp.isRemoved(), "the clamp was not broken");
            helper.assertTrue(!clamp.isLocked() && !clamp.jointHolds() && clamp.status() == Status.RELEASED,
                    "broken, the clamp: " + clamp.status() + (clamp.jointHolds() ? ", its joint still holding" : ""));
            Vec3 heldAt = onShip(ship, other);
            ShipSpeed.set(ship, new Vec3(0.0, 0.0, 8.0));
            helper.runAfterDelay(20, () -> {
                double apart = onShip(ship, other).distanceTo(heldAt);
                helper.assertTrue(apart > 0.5, "the ship of a broken clamp still follows: " + apart + " blocks off");
                helper.succeed();
            });
        });
    }

    /**
     * A clamp holding a ship, both kept loaded by tickets, and the server stops and saves. Its joint is not saved: what the clamp saved
     * has to make it again after the restart ({@link #aMagClampHoldsOverARestartAfterRestart}).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aMagClampHoldsOverARestartBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        lockedPair(helper, space, RESTART_SPOT, (ship, other, clamp) -> {
            ship.setName(HOLDER_SHIP);
            other.setName(HELD_SHIP);
            helper.assertTrue(com.voidreclaimer.ship.ShipTickets.hold(space, ship, RESTART_HOLDER)
                    && com.voidreclaimer.ship.ShipTickets.hold(space, other, RESTART_HOLDER), "a ticket was refused");
            helper.runAfterDelay(10, helper::succeed);
        });
    }

    /** After the restart the clamp holds the ship again where it lay, and pushed, its ship carries the other along. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aMagClampHoldsOverARestartAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        StationGameTests.whenShip(helper, space, HOLDER_SHIP, true, 40, () -> StationGameTests.whenShip(helper, space, HELD_SHIP, true, 40, () -> {
            ServerSubLevel ship = StationGameTests.shipNamed(space, HOLDER_SHIP);
            ServerSubLevel other = StationGameTests.shipNamed(space, HELD_SHIP);
            MagClampBlockEntity clamp = clampOf(space, ship);
            helper.assertTrue(clamp != null, "no clamp aboard the ship after the restart");
            whenHolding(helper, clamp, 20, () -> {
                helper.assertTrue(other.getUniqueId().equals(clamp.held()) && clamp.status() == Status.LOCKED,
                        "after the restart the clamp holds " + clamp.held() + " (" + clamp.status() + "), not " + other.getUniqueId());
                Vec3 heldAt = onShip(ship, other);
                Vec3 otherFrom = ShipHistory.centreOfMass(other);
                ShipSpeed.set(ship, new Vec3(0.0, 0.0, 4.0));
                helper.runAfterDelay(20, () -> {
                    double off = onShip(ship, other).distanceTo(heldAt);
                    double moved = ShipHistory.centreOfMass(other).subtract(otherFrom).z;
                    com.voidreclaimer.ship.ShipTickets.release(space, ship, RESTART_HOLDER);
                    com.voidreclaimer.ship.ShipTickets.release(space, other, RESTART_HOLDER);
                    var ships = SubLevelContainer.getContainer(space);
                    ships.removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
                    ships.removeSubLevel(other, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
                    helper.assertTrue(off < 0.25 && moved > 0.3, String.format(Locale.ROOT,
                            "after the restart the held ship moved %.2f blocks and lies %.3f blocks from where it was held", moved, off));
                    helper.succeed();
                });
            });
        }));
    }

    /** Runs {@code then} once the clamp's joint holds again, looking every 5 ticks. */
    private static void whenHolding(GameTestHelper helper, MagClampBlockEntity clamp, int looks, Runnable then) {
        if (clamp.jointHolds()) {
            then.run();
        } else if (looks <= 0) {
            helper.fail("after the restart the clamp never held its ship again: " + clamp.status() + (clamp.isLocked() ? ", locked" : ", not locked"));
        } else {
            helper.runAfterDelay(5, () -> whenHolding(helper, clamp, looks - 1, then));
        }
    }

    private interface Locked {
        void run(ServerSubLevel ship, ServerSubLevel other, MagClampBlockEntity clamp);
    }

    /** A ship with a clamp facing east, and a two-block ship against its face that the clamp, turned on, has locked to. */
    private static void lockedPair(GameTestHelper helper, ServerLevel space, BlockPos pos, Locked then) {
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-8, -8, -8), pos.offset(8, 8, 8))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            space.setBlock(pos, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            space.setBlock(pos.east(), ModBlocks.MAG_CLAMP.get().defaultBlockState().setValue(MagClampBlock.FACING, Direction.EAST), 2);
            ServerSubLevel ship = assemble(space, pos);
            helper.assertTrue(ship != null, "the clamp's ship was not made");
            MagClampBlockEntity clamp = clampOf(space, ship);
            helper.assertTrue(clamp != null, "no clamp aboard the ship");
            space.setBlock(pos.offset(2, 0, 0), Blocks.IRON_BLOCK.defaultBlockState(), 2);
            space.setBlock(pos.offset(3, 0, 0), Blocks.IRON_BLOCK.defaultBlockState(), 2);
            ServerSubLevel other = assemble(space, pos.offset(2, 0, 0));
            helper.assertTrue(other != null && other != ship, "the other ship was not made");
            clamp.setComputerOn(true);
            helper.runAfterDelay(12, () -> {
                helper.assertTrue(clamp.isLocked() && clamp.jointHolds(), "turned on, the clamp did not lock: " + clamp.status());
                then.run(ship, other, clamp);
            });
        });
    }

    @AfterBatch(batch = "mag_clamp")
    public static void afterMagClamp(ServerLevel level) {
        ShipSpeedLimitGameTests.sweepRestore();
        var ships = SubLevelContainer.getContainer(level.getServer().getLevel(com.voidreclaimer.space.ModDimensions.DEEP_SPACE));
        for (ServerSubLevel ship : List.copyOf(ships.getAllSubLevels())) {
            var at = ship.logicalPose().position();
            if (Math.abs(at.x() - AREA.getX()) < 200 && Math.abs(at.z() - AREA.getZ()) < 200) {
                ships.removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
            }
        }
    }

    private static ServerSubLevel assemble(ServerLevel space, BlockPos from) {
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(from, space, 100, null);
        return SubLevelAssemblyHelper.assembleBlocks(space, from, gathered.blocks(), gathered.boundingBox());
    }

    /** Where {@code other}'s centre of mass is in {@code ship}'s own blocks. */
    private static Vec3 onShip(ServerSubLevel ship, ServerSubLevel other) {
        return ship.logicalPose().transformPositionInverse(ShipHistory.centreOfMass(other));
    }

    private static MagClampBlockEntity clampOf(ServerLevel space, ServerSubLevel ship) {
        for (BlockPos at : Ships.blocksOf(space, ship)) {
            if (space.getBlockEntity(at) instanceof MagClampBlockEntity clamp) {
                return clamp;
            }
        }
        return null;
    }
}
