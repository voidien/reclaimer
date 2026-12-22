package com.voidreclaimer.gametest.held;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.MagClampEvent;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.ships.ShipSpeedLimitGameTests;
import com.voidreclaimer.gametest.ships.StationGameTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.MagClampBlock;
import com.voidreclaimer.ship.MagClampBlockEntity;
import com.voidreclaimer.ship.MagClampBlockEntity.Status;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.motion.ShipHistory;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

/** The Mag Clamp (`docs/design/ships-and-stations.md`, "Mag Clamp"; the owner's picks of 2026-11-16, the Antenna and Mag Clamp page). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MagClampGameTests {
    private static final BlockPos AREA = new BlockPos(3_400, 230, 3_500);
    /**
     * The slow pull's spot, 200 blocks east of {@link #AREA}: just past the reach of {@link #afterMagClamp}'s sweep, whose ships it
     * never took (both of the slow pull's ships were left loaded for the rest of the run until 2026-11-30).
     */
    private static final BlockPos SLOW_SPOT = AREA.offset(200, 0, 0);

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
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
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
            // The clamp looks for a ship only once its new ship's plot ticks (PlotTicks); then it has 12 ticks.
            PlotTicks.whenAboardTicks(helper, () -> ship, 12, () -> {
                helper.assertTrue(clamp.isLocked() && other.getUniqueId().equals(clamp.held()) && clamp.status() == Status.LOCKED,
                        "turned on, the clamp did not lock to the other ship: " + clamp.status());
                helper.assertTrue(clamp.jointHolds(), "no joint holds the other ship");
                // What `debug tug` says of it (idea n1130e-debug-tug), read where the clamp stands, in its ship's plot.
                java.util.List<String> said = com.voidreclaimer.debug.TugReadout.lines(space, clamp.getBlockPos());
                helper.assertTrue(said.size() == 3
                        && said.get(0).equals("Mag Clamp at " + clamp.getBlockPos().toShortString() + ", on ship " + ship.getUniqueId().toString().substring(0, 8) + "; status locked")
                        && said.get(1).startsWith("On: yes (by a computer: yes); energy ")
                        && said.get(2).equals("Holds ship " + other.getUniqueId().toString().substring(0, 8) + ", loaded; the joint holds it now: yes"),
                        "debug tug does not say what the Mag Clamp holds: " + said);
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

    /** A held ship removed for good (by a command or an addon, not only unloaded) is let go as lost, and its clamp holds nothing; turned off, it says so no more. */
    @GameTest(template = "empty", timeoutTicks = 120, batch = "mag_clamp")
    public static void aMagClampLetsAShipRemovedForGoodGoAsLost(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        lockedPair(helper, space, AREA.offset(40, 0, 0), (ship, other, clamp) -> {
            ship.setName("vr_test_mag_lost");
            java.util.UUID gone = other.getUniqueId();
            SubLevelContainer.getContainer(space).removeSubLevel(other, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
            helper.runAfterDelay(12, () -> {
                helper.assertTrue(!clamp.isLocked() && !clamp.jointHolds() && clamp.status() == Status.LOST,
                        "the held ship was removed, yet the clamp: " + clamp.status() + (clamp.isLocked() ? ", still holding it" : ""));
                List<MagClampEvent> told = told(ship);
                helper.assertTrue(told.size() == 1 && told.get(0) instanceof MagClampEvent.LetGo lost && lost.isLost()
                        && lost.getReason() == MagClampEvent.LetGo.Reason.LOST && gone.equals(lost.getHeld()), "told of the loss: " + told);
                clamp.setComputerOn(false);
                helper.runAfterDelay(12, () -> {
                    helper.assertTrue(clamp.status() == Status.IDLE, "turned off after a loss: " + clamp.status());
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A clamp set down in the world with its ship's blocks (a station's Anchor, Aeronautics' disassembly), which copies its data, lets the
     * vessel it held go and reads not_on_ship: left holding, it said "Locked on." for good and the other vessel was refused a jump
     * ({@code MagClamps.isHeld}). Made-up data in the world, as a set-down copies it.
     */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aMagClampSetDownInTheWorldLetsItsShipGo(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at, ModBlocks.MAG_CLAMP.get().defaultBlockState().setValue(MagClampBlock.FACING, Direction.EAST));
        ServerLevel level = helper.getLevel();
        MagClampBlockEntity clamp = (MagClampBlockEntity) helper.getBlockEntity(at);
        java.util.UUID other = java.util.UUID.randomUUID();
        net.minecraft.nbt.CompoundTag copied = new net.minecraft.nbt.CompoundTag();
        copied.putUUID("held_ship", other);
        copied.putString("held_level", level.dimension().location().toString());
        copied.putBoolean("computer_on", true);
        clamp.loadWithComponents(copied, level.registryAccess());
        clamp.onLoad();
        helper.assertTrue(clamp.isLocked() && com.voidreclaimer.ship.MagClamps.isHeld(other), "the made-up data didn't load");
        helper.runAfterDelay(15, () -> {
            helper.assertTrue(!clamp.isLocked() && clamp.status() == Status.NOT_ON_SHIP, "a clamp set down in the world still holds a vessel: " + clamp.status());
            helper.assertTrue(!com.voidreclaimer.ship.MagClamps.isHeld(other), "the vessel a set-down clamp held still counts as held");
            helper.succeed();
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
     * The Helm's Mag Clamps key ({@code MagClamps.toggle}, Ctrl+P at a Helm): every clamp aboard is switched on, then all off; another
     * vessel's clamp is left alone; and with any clamp aboard on already (a computer's), the key switches them all off.
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "mag_clamp")
    public static void theHelmKeySwitchesEveryClampAboard(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = AREA.offset(0, 0, 100);
        BlockPos far = pos.offset(0, 0, 12);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-8, -8, -8), pos.offset(8, 8, 20))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            space.setBlock(pos, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            space.setBlock(pos.east(), ModBlocks.MAG_CLAMP.get().defaultBlockState().setValue(MagClampBlock.FACING, Direction.EAST), 2);
            space.setBlock(pos.west(), ModBlocks.MAG_CLAMP.get().defaultBlockState().setValue(MagClampBlock.FACING, Direction.WEST), 2);
            ServerSubLevel ship = assemble(space, pos);
            space.setBlock(far, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            space.setBlock(far.east(), ModBlocks.MAG_CLAMP.get().defaultBlockState().setValue(MagClampBlock.FACING, Direction.EAST), 2);
            ServerSubLevel other = assemble(space, far);
            helper.assertTrue(ship != null && other != null && ship != other, "the two vessels were not made");
            // A block entity new in a plot is told it loaded at the next tick.
            helper.runAfterDelay(3, () -> {
                List<MagClampBlockEntity> aboard = clampsOf(space, ship);
                MagClampBlockEntity elsewhere = clampOf(space, other);
                helper.assertTrue(aboard.size() == 2 && elsewhere != null, "clamps aboard: " + aboard.size() + ", on the other vessel: " + elsewhere);
                com.voidreclaimer.ship.MagClamps.Toggled on = com.voidreclaimer.ship.MagClamps.toggle(space, ship.getUniqueId());
                helper.assertTrue(on.clamps() == 2 && on.on() && on.keptOn() == 0, "the key's first press: " + on);
                helper.assertTrue(aboard.stream().allMatch(MagClampBlockEntity::computerOn), "a clamp aboard stayed off");
                helper.assertTrue(!elsewhere.computerOn(), "another vessel's clamp was switched on");
                com.voidreclaimer.ship.MagClamps.Toggled off = com.voidreclaimer.ship.MagClamps.toggle(space, ship.getUniqueId());
                helper.assertTrue(off.clamps() == 2 && !off.on() && aboard.stream().noneMatch(MagClampBlockEntity::computerOn), "the second press: " + off);
                aboard.get(0).setComputerOn(true);
                com.voidreclaimer.ship.MagClamps.Toggled any = com.voidreclaimer.ship.MagClamps.toggle(space, ship.getUniqueId());
                helper.assertTrue(!any.on() && aboard.stream().noneMatch(MagClampBlockEntity::computerOn), "with one clamp on, the press: " + any);
                helper.succeed();
            });
        });
    }

    /**
     * A clamp tells the game bus as it locks, holds and lets go ({@code MagClampEvent}: Lock, then Locked once the joint is made, then
     * LetGo); a listener that cancels the lock keeps the two apart, the clamp reads refused and no Locked is told (the test listener refuses
     * every clamp on a ship named {@code vr_test_refuse_mag_lock}). A look at a clamp already holding tells nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 120, batch = "mag_clamp")
    public static void aMagClampTellsOfItsLocksAndAListenerCanRefuseOne(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        twoShips(helper, space, AREA.offset(0, 0, 60), 0, (ship, other, clamp) -> {
            ship.setName(TestEventListeners.REFUSE_MAG_LOCK);
            Status refused = clamp.lock();
            helper.assertTrue(refused == Status.REFUSED && !clamp.isLocked() && !clamp.jointHolds(), "a refused lock: " + refused);
            List<MagClampEvent> told = told(ship);
            helper.assertTrue(told.size() == 1 && told.get(0) instanceof MagClampEvent.Lock lock && other.getUniqueId().equals(lock.getHeld())
                    && lock.getClamp().equals(clamp.getBlockPos()), "told of the refused lock: " + told);
            ship.setName("vr_test_mag_told");
            Status locked = clamp.lock();
            helper.assertTrue(locked == Status.LOCKED && clamp.jointHolds(), "the lock let through: " + locked);
            helper.assertTrue(clamp.release() == Status.RELEASED, "letting go: " + clamp.status());
            told = told(ship);
            // The lock, then the hold it made (Locked, told only), then the let-go. The refused lock told no Locked.
            helper.assertTrue(told.size() == 4 && told.get(1) instanceof MagClampEvent.Lock && told.get(2) instanceof MagClampEvent.Locked made
                    && other.getUniqueId().equals(made.getHeld()) && ship.getUniqueId().equals(made.getClampShip()) && made.getClamp().equals(clamp.getBlockPos())
                    && told.get(3) instanceof MagClampEvent.LetGo letGo
                    && letGo.getReason() == MagClampEvent.LetGo.Reason.RELEASED && !letGo.isLost() && other.getUniqueId().equals(letGo.getHeld()),
                    "told of the lock, the hold and the let-go: " + told);
            // Locked again, then looked at again while it holds: one more Locked, none for the second look, and then broken it lets go and says why.
            helper.assertTrue(clamp.lock() == Status.LOCKED, "locked again: " + clamp.status());
            helper.assertTrue(clamp.lock() == Status.LOCKED, "looked at again: " + clamp.status());
            told = told(ship);
            helper.assertTrue(told.size() == 6 && told.get(4) instanceof MagClampEvent.Lock && told.get(5) instanceof MagClampEvent.Locked,
                    "told once of the second hold, and not of a look at a clamp already holding: " + told);
            space.destroyBlock(clamp.getBlockPos(), false);
            told = told(ship);
            helper.assertTrue(told.size() == 7 && told.get(6) instanceof MagClampEvent.LetGo broken && broken.getReason() == MagClampEvent.LetGo.Reason.BROKEN
                    && other.getUniqueId().equals(broken.getHeld()), "told of the let-go of a broken clamp: " + told);
            helper.succeed();
        });
    }

    /** What the clamps of {@code ship} told the game bus, in order ({@code TestEventListeners.MAG_CLAMPS}). */
    private static List<MagClampEvent> told(ServerSubLevel ship) {
        return TestEventListeners.MAG_CLAMPS.stream().filter(event -> event.getClampShip().equals(ship.getUniqueId())).toList();
    }

    /**
     * A clamp turned on, with energy, and another ship 2 blocks past its face: it pulls the two together gently, never closing faster
     * than config {@code magClamp.closeSpeed} (0.8 blocks a second), pays for the pull in Forge Energy, and locks once they touch.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "mag_clamp")
    public static void aMagClampPullsAShipInGentlyAndLocks(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        twoShips(helper, space, AREA.offset(120, 0, 0), 2, (ship, other, clamp) -> {
            int full = clamp.energyCapacity();
            clamp.energy().receiveEnergy(full, false);
            clamp.setComputerOn(true);
            Pulled seen = new Pulled();
            watchPull(helper, ship, other, clamp, seen, 240, () -> {
                String said = String.format(Locale.ROOT, "after %d ticks: %s, fastest closing %.3f blocks a second, pulling seen %s, energy %d of %d",
                        seen.ticks, clamp.status(), seen.fastest, seen.pulling, clamp.storedEnergy(), full);
                VoidReclaimer.LOGGER.info("MAG CLAMP pull: {}", said);
                helper.assertTrue(seen.pulling, "the clamp never pulled: " + said);
                helper.assertTrue(clamp.isLocked() && clamp.jointHolds() && clamp.status() == Status.LOCKED
                        && other.getUniqueId().equals(clamp.held()), "the clamp did not pull the ship in and lock: " + said);
                helper.assertTrue(seen.fastest > 0.2 && seen.fastest < 0.95, "the two did not close gently: " + said);
                // Equal and opposite: the pair as a whole gains no speed. A pull given to one ship only would show here.
                helper.assertTrue(seen.momentum < 0.15 * seen.shared * 0.8, String.format(Locale.ROOT,
                        "the pair gained momentum %.3f (reduced mass %.2f): the pull was not equal and opposite; %s", seen.momentum, seen.shared, said));
                helper.assertTrue(clamp.storedEnergy() < full, "the pull took no energy: " + said);
                // Saved and loaded, it keeps what is left of its energy.
                MagClampBlockEntity copy = new MagClampBlockEntity(clamp.getBlockPos(), clamp.getBlockState());
                copy.loadWithComponents(clamp.saveWithoutMetadata(space.registryAccess()), space.registryAccess());
                helper.assertTrue(copy.storedEnergy() == clamp.storedEnergy(),
                        "saved and loaded, the clamp has " + copy.storedEnergy() + " FE, not " + clamp.storedEnergy());
                helper.succeed();
            });
        });
    }

    /** Whether the clamp's goggle lines hold the text {@code key}. */
    private static boolean says(MagClampBlockEntity clamp, String key) {
        java.util.List<net.minecraft.network.chat.Component> lines = new java.util.ArrayList<>();
        clamp.addMachineLines(lines);
        return lines.stream().anyMatch(line -> line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents said && said.getKey().equals(key));
    }

    /** A clamp turned on without energy pulls nothing: the other ship stays where it lay, and the clamp says why. */
    @GameTest(template = "empty", timeoutTicks = 160, batch = "mag_clamp")
    public static void aMagClampWithoutEnergyPullsNothing(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        twoShips(helper, space, AREA.offset(160, 0, 0), 2, (ship, other, clamp) -> {
            Vec3 from = onShip(ship, other);
            clamp.setComputerOn(true);
            helper.runAfterDelay(30, () -> {
                double moved = onShip(ship, other).distanceTo(from);
                String said = String.format(Locale.ROOT, "%s, pulling %s, the other ship moved %.3f blocks toward it, energy %d",
                        clamp.status(), clamp.isPulling(), moved, clamp.storedEnergy());
                helper.assertTrue(clamp.status() == Status.NO_ENERGY && !clamp.isPulling() && !clamp.isLocked(), "without energy the clamp: " + said);
                helper.assertTrue(moved < 0.05, "without energy the other ship was pulled: " + said);
                // A client hears the status and says it on the goggles; a save does not hold it.
                MagClampBlockEntity seen = new MagClampBlockEntity(clamp.getBlockPos(), clamp.getBlockState());
                CompoundTag sent = clamp.getUpdateTag(space.registryAccess());
                seen.loadWithComponents(sent, space.registryAccess());
                helper.assertTrue(seen.status() == Status.NO_ENERGY && says(seen, "message.void_reclaimer.mag_clamp.no_energy"),
                        "a client's goggles do not say why the clamp pulls nothing: " + sent);
                sent.putString("shown_status", Status.STALLED.name());
                seen.loadWithComponents(sent, space.registryAccess());
                helper.assertTrue(says(seen, "goggles.void_reclaimer.mag_clamp.stalled"), "a client's goggles do not say that the pull has stalled");
                helper.assertTrue(!clamp.saveWithoutMetadata(space.registryAccess()).contains("shown_status"), "the status a client is sent was saved");
                helper.succeed();
            });
        });
    }

    /**
     * A ship one clamp holds already is not pulled by a second clamp of the same ship ({@code MagClampPull.heldAboard}): locked, there is
     * nothing to pull it in by, so the second clamp, with a block of the held ship one cell past its face, says there is nothing there
     * and keeps its energy. Without the rule it pulled against its own ship's lock and paid for it for as long as it was on.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "mag_clamp")
    public static void aSecondClampLeavesAShipItsOwnShipHoldsAlone(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = AREA.offset(0, 0, 180);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-8, -8, -8), pos.offset(8, 8, 8))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            // The clamps' ship: a bar of three along z with a clamp facing east at each end.
            for (int z = 0; z <= 2; z++) {
                space.setBlock(pos.offset(0, 0, z), Blocks.IRON_BLOCK.defaultBlockState(), 2);
            }
            space.setBlock(pos.offset(1, 0, 0), ModBlocks.MAG_CLAMP.get().defaultBlockState().setValue(MagClampBlock.FACING, Direction.EAST), 2);
            space.setBlock(pos.offset(1, 0, 2), ModBlocks.MAG_CLAMP.get().defaultBlockState().setValue(MagClampBlock.FACING, Direction.EAST), 2);
            ServerSubLevel ship = assemble(space, pos);
            helper.assertTrue(ship != null, "the clamps' ship was not made");
            List<MagClampBlockEntity> clamps = clampsOf(space, ship);
            helper.assertTrue(clamps.size() == 2, "the ship has " + clamps.size() + " clamps, not two");
            // The other ship: against the first clamp's face, and round to one empty cell past the second's.
            for (BlockPos at : List.of(pos.offset(2, 0, 0), pos.offset(3, 0, 0), pos.offset(3, 0, 1), pos.offset(3, 0, 2))) {
                space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            }
            ServerSubLevel other = assemble(space, pos.offset(2, 0, 0));
            helper.assertTrue(other != null && other != ship, "the other ship was not made");
            clamps.forEach(clamp -> clamp.setComputerOn(true));
            PlotTicks.whenAboardTicks(helper, () -> ship, 15, () -> {
                List<MagClampBlockEntity> locked = clamps.stream().filter(clamp -> clamp.isLocked() && clamp.jointHolds()).toList();
                helper.assertTrue(locked.size() == 1 && other.getUniqueId().equals(locked.get(0).held()),
                        "one clamp should hold the other ship; the two say " + clamps.get(0).status() + " and " + clamps.get(1).status());
                MagClampBlockEntity second = clamps.get(clamps.get(0) == locked.get(0) ? 1 : 0);
                int full = second.energyCapacity();
                second.energy().receiveEnergy(full, false);
                helper.runAfterDelay(20, () -> {
                    String said = second.status() + ", pulling " + second.isPulling() + ", energy " + second.storedEnergy() + " of " + full;
                    helper.assertTrue(second.status() == Status.NOTHING_THERE && !second.isPulling() && !second.isLocked(),
                            "the second clamp did not leave the held ship alone: " + said);
                    helper.assertTrue(second.storedEnergy() == full, "the second clamp paid for a pull on a ship its own ship holds: " + said);
                    helper.assertTrue(locked.get(0).isLocked() && locked.get(0).jointHolds(), "the first clamp let go: " + locked.get(0).status());
                    helper.succeed();
                });
            });
        });
    }

    /**
     * The same pair the other way round: a clamp facing a ship whose own clamp holds this clamp's ship is not pulling it either
     * ({@code heldAboard} asked of the other ship too). Measured 2026-11-29 before the rule: the clamp pulled against the other ship's
     * lock and paid 200 FE in its first 20 ticks, and would have gone on paying until the stall rule stopped it 100 ticks in.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "mag_clamp")
    public static void aClampLeavesAShipWhoseOwnClampHoldsItsShipAlone(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = AREA.offset(40, 0, 60);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-8, -8, -8), pos.offset(8, 8, 8))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            // This ship: a bar of three along z with a clamp facing east at one end and an iron block at the other.
            for (int z = 0; z <= 2; z++) {
                space.setBlock(pos.offset(0, 0, z), Blocks.IRON_BLOCK.defaultBlockState(), 2);
            }
            space.setBlock(pos.offset(1, 0, 2), Blocks.IRON_BLOCK.defaultBlockState(), 2);
            space.setBlock(pos.offset(1, 0, 0), ModBlocks.MAG_CLAMP.get().defaultBlockState().setValue(MagClampBlock.FACING, Direction.EAST), 2);
            ServerSubLevel ship = assemble(space, pos);
            helper.assertTrue(ship != null, "this clamp's ship was not made");
            MagClampBlockEntity mine = clampOf(space, ship);
            // The other ship: a bar one empty cell past this clamp's face, with its own clamp facing west against the iron block.
            for (int z = 0; z <= 2; z++) {
                space.setBlock(pos.offset(3, 0, z), Blocks.IRON_BLOCK.defaultBlockState(), 2);
            }
            space.setBlock(pos.offset(2, 0, 2), ModBlocks.MAG_CLAMP.get().defaultBlockState().setValue(MagClampBlock.FACING, Direction.WEST), 2);
            ServerSubLevel other = assemble(space, pos.offset(3, 0, 0));
            helper.assertTrue(other != null && other != ship, "the other ship was not made");
            MagClampBlockEntity theirs = clampOf(space, other);
            helper.assertTrue(mine != null && theirs != null, "a clamp is missing: this ship's " + mine + ", the other's " + theirs);
            theirs.setComputerOn(true);
            PlotTicks.whenAboardTicks(helper, () -> other, 15, () -> {
                helper.assertTrue(theirs.isLocked() && theirs.jointHolds() && ship.getUniqueId().equals(theirs.held()),
                        "the other ship's clamp should hold this ship: " + theirs.status());
                int full = mine.energyCapacity();
                mine.energy().receiveEnergy(full, false);
                mine.setComputerOn(true);
                helper.runAfterDelay(20, () -> {
                    String said = mine.status() + ", pulling " + mine.isPulling() + ", energy " + mine.storedEnergy() + " of " + full;
                    helper.assertTrue(mine.status() == Status.NOTHING_THERE && !mine.isPulling() && !mine.isLocked(),
                            "this clamp did not leave alone a ship that holds its own: " + said);
                    helper.assertTrue(mine.storedEnergy() == full, "this clamp paid for a pull on a ship that holds its own: " + said);
                    helper.assertTrue(theirs.isLocked() && theirs.jointHolds(), "the other ship's clamp let go: " + theirs.status());
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A clamp pulling a ship that rock between them holds still stalls once the ships have come no nearer in twenty looks, and pays no
     * more after it. The pull's own push reads as a closing speed of about 0.025 blocks a second against the rock, over the old speed
     * limit of 0.01, so a clamp that read the speed paid about 10 FE a tick for as long as it was on (measured 2026-11-23); it reads the
     * ships' distance now.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "mag_clamp")
    public static void aMagClampStopsPayingForAPullRockHasStopped(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = AREA.offset(0, 0, 140);
        twoShips(helper, space, pos, 2, (ship, other, clamp) -> {
            // Two blocks of stone in the gap, in the world: the reach line ignores them, and the ships cannot pass them.
            BlockPos stone = pos.offset(2, 0, 0);
            space.setBlock(stone, Blocks.STONE.defaultBlockState(), 2);
            space.setBlock(stone.east(), Blocks.STONE.defaultBlockState(), 2);
            int full = clamp.energyCapacity();
            clamp.energy().receiveEnergy(full, false);
            Vec3 from = onShip(ship, other);
            clamp.setComputerOn(true);
            int[] paid = new int[2];
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(clamp.status() == Status.STALLED, "the clamp has not stalled against the rock: "
                            + clamp.status() + ", " + (full - clamp.storedEnergy()) + " FE paid, the other ship moved "
                            + String.format(Locale.ROOT, "%.3f", onShip(ship, other).distanceTo(from)) + " blocks"))
                    .thenExecute(() -> paid[0] = clamp.storedEnergy())
                    .thenIdle(60)
                    .thenExecute(() -> {
                        try {
                            String said = String.format(Locale.ROOT, "%s, %d FE paid by the stall and %d FE after it, the other ship moved %.3f blocks",
                                    clamp.status(), full - paid[0], paid[0] - clamp.storedEnergy(), onShip(ship, other).distanceTo(from));
                            helper.assertTrue(clamp.status() == Status.STALLED && !clamp.isPulling() && !clamp.isLocked(),
                                    "the clamp did not stay stalled: " + said);
                            helper.assertTrue(clamp.storedEnergy() == paid[0], "the clamp paid on after it stalled: " + said);
                            helper.assertTrue(onShip(ship, other).distanceTo(from) < 0.2, "the rock did not hold the other ship: " + said);
                            helper.assertTrue(paid[0] < full, "the clamp never paid for a pull, so it was not pulling before it stalled: " + said);
                        } finally {
                            space.setBlock(stone, Blocks.AIR.defaultBlockState(), 2);
                            space.setBlock(stone.east(), Blocks.AIR.defaultBlockState(), 2);
                        }
                        helper.succeed();
                    });
        });
    }

    /**
     * A pull that is slow and honest is not a stall. At a closing speed of 0.2 blocks a second the ships need about ten seconds to meet,
     * well past the twenty looks (about 105 ticks) a stall reads, but every look gains ground, so the clamp is still pulling, and has paid,
     * at tick 130, and has not locked yet. Tested from this side: a stall gain too large for an honest pull would stall it.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "mag_clamp_slow")
    public static void aSlowPullIsNotAStall(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        Config.MAG_CLAMP_CLOSE_SPEED.set(0.2);
        ServerLevel space = TestPlayers.deepSpace(helper);
        twoShips(helper, space, SLOW_SPOT, 2, (ship, other, clamp) -> {
            int full = clamp.energyCapacity();
            clamp.energy().receiveEnergy(full, false);
            Vec3 from = onShip(ship, other);
            clamp.setComputerOn(true);
            helper.runAfterDelay(130, () -> {
                try {
                    String said = String.format(Locale.ROOT, "%s, the other ship moved %.3f blocks toward the clamp, %d FE paid",
                            clamp.status(), onShip(ship, other).distanceTo(from), full - clamp.storedEnergy());
                    helper.assertTrue(clamp.status() != Status.STALLED, "a slow pull was read as a stall: " + said);
                    helper.assertTrue(clamp.status() == Status.PULLING && clamp.isPulling() && !clamp.isLocked(),
                            "the clamp was not still pulling after 130 ticks at 0.2 blocks a second: " + said);
                    helper.assertTrue(onShip(ship, other).distanceTo(from) > 0.5, "the other ship was not brought nearer: " + said);
                    helper.assertTrue(clamp.storedEnergy() < full, "the pull took no energy: " + said);
                } finally {
                    Config.MAG_CLAMP_CLOSE_SPEED.set(Config.MAG_CLAMP_CLOSE_SPEED.getDefault());
                    removeNear(space, SLOW_SPOT);
                }
                List<ServerSubLevel> left = shipsNear(space, SLOW_SPOT);
                helper.assertTrue(left.isEmpty(), "the slow pull left " + left.size() + " ship(s) loaded at its spot");
                helper.succeed();
            });
        });
    }

    @AfterBatch(batch = "mag_clamp_slow")
    public static void afterSlowClamp(ServerLevel level) {
        Config.MAG_CLAMP_CLOSE_SPEED.set(Config.MAG_CLAMP_CLOSE_SPEED.getDefault());
        afterMagClamp(level);
        // The sweep above reaches 200 blocks from AREA and no further, so the slow pull's ships, if its test failed first, go here.
        removeNear(level.getServer().getLevel(com.voidreclaimer.space.ModDimensions.DEEP_SPACE), SLOW_SPOT);
    }

    /** Every ship still loaded within 24 blocks of {@code spot}, so a piece broken off a test's ship is one too. */
    private static List<ServerSubLevel> shipsNear(ServerLevel space, BlockPos spot) {
        List<ServerSubLevel> near = new java.util.ArrayList<>();
        Vec3 centre = Vec3.atCenterOf(spot);
        for (ServerSubLevel ship : SubLevelContainer.getContainer(space).getAllSubLevels()) {
            var at = ship.logicalPose().position();
            if (!ship.isRemoved() && centre.distanceToSqr(at.x(), at.y(), at.z()) < 24.0 * 24.0) {
                near.add(ship);
            }
        }
        return near;
    }

    /** Removes every ship within 24 blocks of {@code spot}. */
    private static void removeNear(ServerLevel space, BlockPos spot) {
        var ships = SubLevelContainer.getContainer(space);
        for (ServerSubLevel ship : shipsNear(space, spot)) {
            ships.removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
        }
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
        twoShips(helper, space, pos, 0, (ship, other, clamp) -> {
            clamp.setComputerOn(true);
            helper.runAfterDelay(12, () -> {
                helper.assertTrue(clamp.isLocked() && clamp.jointHolds(), "turned on, the clamp did not lock: " + clamp.status());
                then.run(ship, other, clamp);
            });
        });
    }

    /** A ship with a clamp facing east, still off, and a two-block ship {@code gap} blocks past its face, both still. */
    private static void twoShips(GameTestHelper helper, ServerLevel space, BlockPos pos, int gap, Locked then) {
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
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
            space.setBlock(pos.offset(2 + gap, 0, 0), Blocks.IRON_BLOCK.defaultBlockState(), 2);
            space.setBlock(pos.offset(3 + gap, 0, 0), Blocks.IRON_BLOCK.defaultBlockState(), 2);
            ServerSubLevel other = assemble(space, pos.offset(2 + gap, 0, 0));
            helper.assertTrue(other != null && other != ship, "the other ship was not made");
            // Handed over only once the clamp's new ship's plot ticks, so every count of ticks after this is the clamp's own (PlotTicks).
            PlotTicks.whenAboardTicks(helper, () -> ship, 0, () -> then.run(ship, other, clamp));
        });
    }

    /** What a pull test saw, tick by tick. */
    private static final class Pulled {
        double fastest;
        boolean pulling;
        int ticks;
        /** The most the pair's momentum along x strayed from none while it closed: equal and opposite pulls make none. */
        double momentum;
        /** The pair's reduced mass, to judge that by. */
        double shared;
    }

    /**
     * Once a tick (each look scheduling the next, never {@code onEachTick} from inside a scheduled call), until the clamp holds fast or
     * {@code ticks} run out: the fastest the two ships closed at, and whether the clamp was seen pulling.
     */
    private static void watchPull(GameTestHelper helper, ServerSubLevel ship, ServerSubLevel other, MagClampBlockEntity clamp, Pulled seen,
            int ticks, Runnable then) {
        seen.fastest = Math.max(seen.fastest, closing(ship, other));
        seen.pulling |= clamp.isPulling() || clamp.status() == Status.PULLING;
        double a = mass(ship);
        double b = mass(other);
        seen.shared = a * b / Math.max(a + b, 1.0e-9);
        if (!clamp.isLocked()) {
            seen.momentum = Math.max(seen.momentum, Math.abs(a * speedX(ship) + b * speedX(other)));
        }
        seen.ticks++;
        if ((clamp.isLocked() && clamp.jointHolds()) || ticks <= 0) {
            then.run();
        } else {
            helper.runAfterDelay(1, () -> watchPull(helper, ship, other, clamp, seen, ticks - 1, then));
        }
    }

    /** How fast the clamp's ship (west) and the other (east) close along x, in blocks a second. */
    private static double closing(ServerSubLevel ship, ServerSubLevel other) {
        return speedX(ship) - speedX(other);
    }

    private static double mass(ServerSubLevel ship) {
        return ship.getMassTracker() == null ? 0.0 : ship.getMassTracker().getMass();
    }

    private static double speedX(ServerSubLevel ship) {
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        return body == null || !body.isValid() ? 0.0 : body.getLinearVelocity(new Vector3d()).x;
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

    private static List<MagClampBlockEntity> clampsOf(ServerLevel space, ServerSubLevel ship) {
        List<MagClampBlockEntity> found = new java.util.ArrayList<>();
        for (BlockPos at : Ships.blocksOf(space, ship)) {
            if (space.getBlockEntity(at) instanceof MagClampBlockEntity clamp) {
                found.add(clamp);
            }
        }
        return found;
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
