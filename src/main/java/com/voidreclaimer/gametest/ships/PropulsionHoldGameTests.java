package com.voidreclaimer.gametest.ships;

import static com.voidreclaimer.gametest.ships.AeronauticsGameTests.clearArea;
import static com.voidreclaimer.gametest.ships.AeronauticsGameTests.command;
import static com.voidreclaimer.gametest.ships.AeronauticsGameTests.nameShip;
import static com.voidreclaimer.gametest.ships.AeronauticsGameTests.removeShip;
import static com.voidreclaimer.gametest.ships.AeronauticsGameTests.shipNamed;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.HelmPeripheral;
import com.voidreclaimer.debug.PropulsionReadout;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.cc.CCPeripheralGameTests;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.ship.HelmBlock;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.PilotAxes;
import com.voidreclaimer.ship.PropulsionThrusters;
import com.voidreclaimer.ship.ShipTickets;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.ThrustAllocator;
import dan200.computercraft.api.lua.LuaException;
import dev.propulsionteam.propulsionsimulated.PropulsionConfig;
import dev.propulsionteam.propulsionsimulated.content.thruster.AbstractThrusterBlockEntity;
import dev.propulsionteam.propulsionsimulated.content.thruster.ion_thruster.IonThrusterBlockEntity;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * i100's first step ({@code docs/design/ships-and-stations.md}, "The Helm over Propulsion's thrusters"): before a Helm commands Create
 * Propulsion's thrusters, a test that its speed hold settles on them alone. Propulsion's thrusters answer late (a ten-tick start-up, their
 * thrust worked out again every 1 to 10 ticks), while the Helm's holds expect an answer the same tick. So this runs the Helm's own hold each
 * tick, {@link ThrustAllocator#holdRequest} with the Helm's dead band and ramp and then {@link ThrustAllocator#throttles}, toward a speed
 * along the ship's thrusters, as a script's velocity command does, and hands each throttle to a Propulsion thruster the way its CC
 * peripheral does: {@code PERIPHERAL} mode and a digital input of 0 to 1. Propulsion is MIT, so its classes are read and called. Then the
 * Helm's own takeover: it flies them and gives them back. In the Aeronautics suite ({@code tools/gametest.sh aero PropulsionHold}).
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class PropulsionHoldGameTests {
    /** The speed held, blocks a second along +x: what a script's velocity command might ask. */
    private static final double HELD = 2.0;
    /** How far from it the ship may be over the last {@link #LAST} ticks to count as settled, blocks a second. */
    private static final double SETTLED = 0.2;
    /** How long the hold runs, ticks. */
    private static final int HOLD_TICKS = 300;
    /** The ticks at the end that must all be settled. */
    private static final int LAST = 60;

    private PropulsionHoldGameTests() {}

    /** What the loop keeps between ticks. */
    private static final class Hold {
        ServerSubLevel ship;
        final List<AbstractThrusterBlockEntity> thrusters = new ArrayList<>();
        final double[] speeds = new double[HOLD_TICKS];
        final StringBuilder trace = new StringBuilder();
        int ticks;
        boolean done;
    }

    /**
     * A ship of stone with a creative thruster at each end, one pushing each way along x, held by the Helm's hold at {@link #HELD} along
     * +x from rest: over its last {@link #LAST} ticks it is within {@link #SETTLED} of that speed.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void theHelmsHoldSettlesOnPropulsionThrusters(GameTestHelper helper) {
        BlockPos pos = new BlockPos(125_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        for (int chunks = -8; chunks <= 8; chunks++) {
            space.setChunkForced((pos.getX() >> 4) + chunks, pos.getZ() >> 4, true);
        }
        Hold hold = new Hold();
        List<String> log = new ArrayList<>();
        // Registered here, not from a scheduled task: from one, its new entries rehash the map GameTestInfo is walking (HullGameTests).
        helper.onEachTick(() -> {
            if (hold.ship != null && !hold.done) {
                step(helper, server, space, pos, hold, log);
            }
        });
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            log.addAll(command(server, space, pos, "fill " + (x - 1) + " " + (y - 1) + " " + (z - 1) + " " + (x + 1) + " " + (y + 1) + " " + (z + 1) + " minecraft:stone"));
            log.addAll(command(server, space, pos, "setblock " + (x + 2) + " " + y + " " + z + " createpropulsion:creative_thruster[facing=east]"));
            log.addAll(command(server, space, pos, "setblock " + (x - 2) + " " + y + " " + z + " createpropulsion:creative_thruster[facing=west]"));
            helper.runAfterDelay(10, () -> {
                log.addAll(command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z));
                nameShip(server, space, pos);
                AeronauticsGameTests.whenAboardTicks(helper, space, pos, 5, () -> {
                    ServerSubLevel ship = shipNamed(space, pos);
                    if (ship == null) {
                        helper.fail("no ship assembled at " + pos + "; setup: " + log);
                        return;
                    }
                    for (BlockPos at : Ships.blocksOf(space, ship)) {
                        if (space.getBlockEntity(at) instanceof AbstractThrusterBlockEntity thruster && thruster.isController()) {
                            thruster.setControlMode(AbstractThrusterBlockEntity.ControlMode.PERIPHERAL);
                            thruster.setDigitalInput(0f);
                            hold.thrusters.add(thruster);
                            log.add("thruster at " + at + " facing " + thruster.getFacing() + " pushes " + thruster.getThrustDirectionLocal());
                        }
                    }
                    if (hold.thrusters.size() != 2) {
                        removeShip(server, space, pos);
                        helper.fail("the ship has " + hold.thrusters.size() + " Propulsion thrusters, not 2; setup: " + log);
                        return;
                    }
                    hold.ship = ship;
                });
            });
        });
    }

    /**
     * A Create Propulsion thruster of a takeover test's vessel: where it stands from the Helm, which way its nozzle faces, and whether a
     * computer flies it.
     */
    private record Spot(int dx, int dy, int dz, String facing, boolean computers) {
        BlockPos from(BlockPos helm) {
            return helm.offset(dx, dy, dz);
        }
    }

    /** The Helm's two, one at each end so W opens whichever pushes north, and a computer's two beside the keel, one each way. */
    private static final List<Spot> SPOTS = List.of(new Spot(0, -1, 2, "south", false), new Spot(0, -1, -4, "north", false),
            new Spot(1, -1, 1, "south", true), new Spot(1, -1, -3, "north", true));
    /** The digital input the Helm's two are left at before it takes them: what it must give back. */
    private static final float OLD_INPUT = 0.25f;
    /** The energy the takeover test's stern thruster, an ion one W leaves shut, is given: the Helm's readout must show it. */
    private static final int CHARGE = 2_000;

    /**
     * i100: the Helm flies Create Propulsion's thrusters and gives them back. A keel with a Helm facing north, an ion thruster at the
     * stern and a creative one at the bow, each in its own {@code NORMAL} mode at a digital input of {@link #OLD_INPUT}, and two more a computer flies
     * ({@code PERIPHERAL} already, at 0). With a pilot holding W the Helm takes its two, opens one, and the vessel goes north, while the
     * computer's two are left as they were. When the pilot gets up the Helm's two are {@code NORMAL} again at {@link #OLD_INPUT}, and the
     * Helm's list of what it took is empty. The stern thruster is an ion one, given {@link #CHARGE} FE, and the Helm's readout shows its energy.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHelmFliesPropulsionThrustersAndGivesThemBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(126_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        for (int chunks = 1; chunks <= 8; chunks++) {
            space.setChunkForced(pos.getX() >> 4, (pos.getZ() >> 4) - chunks, true);
        }
        List<String> log = new ArrayList<>();
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            keel(server, space, pos, SPOTS, log);
            BlockPos stern = SPOTS.get(0).from(pos.above());
            log.addAll(command(server, space, pos, "setblock " + stern.getX() + " " + stern.getY() + " " + stern.getZ()
                    + " createpropulsion:ion_thruster[facing=" + SPOTS.get(0).facing() + "]"));
            helper.runAfterDelay(10, () -> {
                log.addAll(command(server, space, pos, "sable assemble connected " + pos.getX() + " " + pos.getY() + " " + pos.getZ()));
                nameShip(server, space, pos);
                AeronauticsGameTests.whenAboardTicks(helper, space, pos, 5, () -> {
                    HelmBlockEntity helm = AeronauticsGameTests.helmOf(helper, space, pos);
                    BlockPos at = helm.getBlockPos();
                    for (Spot spot : SPOTS) {
                        if (!(space.getBlockEntity(spot.from(at)) instanceof AbstractThrusterBlockEntity thruster)) {
                            removeShip(server, space, pos);
                            helper.fail("no Propulsion thruster at " + spot + " from the Helm at " + at + "; setup: " + log);
                            return;
                        }
                        thruster.setControlMode(spot.computers() ? AbstractThrusterBlockEntity.ControlMode.PERIPHERAL : AbstractThrusterBlockEntity.ControlMode.NORMAL);
                        thruster.setDigitalInput(spot.computers() ? 0f : OLD_INPUT);
                        if (thruster instanceof IonThrusterBlockEntity ion) {
                            ion.getEnergyHandler(null).receiveEnergy(CHARGE, false);
                        }
                    }
                    String before = states(space, at, SPOTS);
                    ServerPlayer player = AeronauticsGameTests.pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.of(
                            true, false, false, false, false, false, false, false, false, false, false, false));
                    // Halfway, the Helm's two load again in place, as after a restart or a move by Sable: Propulsion loads every
                    // thruster as NORMAL, so the Helm must take them again or it flies thrusters that hear only redstone.
                    helper.runAfterDelay(20, () -> {
                        for (Spot spot : OURS) {
                            AbstractThrusterBlockEntity thruster = (AbstractThrusterBlockEntity) space.getBlockEntity(spot.from(at));
                            thruster.loadWithComponents(thruster.saveWithFullMetadata(space.registryAccess()), space.registryAccess());
                        }
                    });
                    helper.runAfterDelay(40, () -> {
                        String flying = states(space, at, SPOTS);
                        int takenFlying = helm.propulsionTaken();
                        // The goggles count every Propulsion thruster aboard with ours, the computer's two among them.
                        int counted = helm.getUpdateTag(space.registryAccess()).getCompound("goggles").getInt("thrusters");
                        HelmBlockEntity.Readout readout = helm.readout();
                        int capacity = ((IonThrusterBlockEntity) space.getBlockEntity(SPOTS.get(0).from(at))).getTotalEnergyCapacityForComputer();
                        ServerSubLevel ship = shipNamed(space, pos);
                        RigidBodyHandle body = ship == null ? null : RigidBodyHandle.of(ship);
                        double north = body == null || !body.isValid() ? 0.0 : -body.getLinearVelocity(new Vector3d()).z();
                        boolean opened = false;
                        boolean computersLeft = true;
                        boolean oursTaken = true;
                        for (Spot spot : SPOTS) {
                            AbstractThrusterBlockEntity thruster = (AbstractThrusterBlockEntity) space.getBlockEntity(spot.from(at));
                            if (spot.computers()) {
                                computersLeft &= mode(space, thruster) == PERIPHERAL && input(space, thruster) == 0f;
                            } else {
                                oursTaken &= mode(space, thruster) == PERIPHERAL;
                                opened |= input(space, thruster) > 0.5f;
                            }
                        }
                        player.stopRiding();
                        boolean flew = oursTaken && opened && computersLeft && takenFlying == 2 && north > 0.2;
                        String seen = String.format(Locale.ROOT, "before %s; flying (taken %d, %.2f b/s north) %s", before, takenFlying, north, flying);
                        helper.runAfterDelay(5, () -> {
                            String after = states(space, at, SPOTS);
                            int takenAfter = helm.propulsionTaken();
                            boolean back = takenAfter == 0;
                            for (Spot spot : SPOTS) {
                                AbstractThrusterBlockEntity thruster = (AbstractThrusterBlockEntity) space.getBlockEntity(spot.from(at));
                                back &= spot.computers()
                                        ? mode(space, thruster) == PERIPHERAL && input(space, thruster) == 0f
                                        : mode(space, thruster) == AbstractThrusterBlockEntity.ControlMode.NORMAL.ordinal() && input(space, thruster) == OLD_INPUT;
                            }
                            removeShip(server, space, pos);
                            TestPlayers.remove(player);
                            if (!flew) {
                                helper.fail("the Helm did not fly its Propulsion thrusters alone: " + seen + "; setup: " + log);
                            } else if (!back) {
                                helper.fail("the Helm did not give its Propulsion thrusters back when the pilot got up: taken " + takenAfter + ", " + after
                                        + "; " + seen);
                            } else if (counted != SPOTS.size()) {
                                helper.fail("the Helm's goggles counted " + counted + " thrusters aboard, not the " + SPOTS.size() + " Propulsion ones");
                            } else if (readout.energy() <= 0 || readout.energyCapacity() != capacity) {
                                helper.fail("the Helm's readout showed " + readout.energy() + " of " + readout.energyCapacity()
                                        + " FE, not the ion thruster's charge of " + CHARGE + " in its " + capacity);
                            } else {
                                helper.succeed();
                            }
                        });
                    });
                });
            });
        });
    }

    /** Where {@link #aVesselSavedMidFlightIsHeldOnItsPropulsionBeforeRestart}'s vessel is built, and the ticket that keeps it loaded over the restart. */
    private static final BlockPos RESTART_SPOT = new BlockPos(127_000, 200, 3_000);
    private static final UUID RESTART_HOLDER = new UUID(1L, 127L);
    /**
     * How long the script flies the restart test's vessel ahead before the save, in ticks: to about 25 b/s, which takes the Helm some 60
     * ticks to stop. The Helm holds from the vessel's first tick after the restart, some 20 ticks before the test can look; saved at 6 b/s
     * it was all but stopped by then.
     */
    private static final int SAVE_AFTER = 60;
    /** The Helm's own two of {@link #SPOTS}. */
    private static final List<Spot> OURS = SPOTS.stream().filter(spot -> !spot.computers()).toList();
    /**
     * The restart test's two: {@link #OURS} level with the Helm, on {@link #block}, so every push passes through the centre of mass. On
     * the takeover test's keel each push also pitched the vessel, and the loss hold, stopping that spin with one thruster and the drift
     * with the other, sped it up (to 108 b/s from 27, still turning).
     */
    private static final List<Spot> LEVEL = OURS.stream()
            .map(spot -> new Spot(spot.dx(), 0, spot.dz(), spot.facing(), false)).toList();

    /**
     * i100 over a real restart: Propulsion loads every thruster as {@code NORMAL}, so a vessel saved while its Helm flew Propulsion's
     * thrusters comes back with them deaf to the Helm unless the Helm takes them again. Before: the takeover test's keel with the Helm's
     * two thrusters at {@link #OLD_INPUT}, kept loaded by a ticket and flown ahead by a script, its Helm left to hold when the script is
     * lost (the default); the test ends while the script flies, so the server saves the vessel moving, its Helm holding.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aVesselSavedMidFlightIsHeldOnItsPropulsionBeforeRestart(GameTestHelper helper) {
        BlockPos pos = RESTART_SPOT;
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        int chunkX = pos.getX() >> 4, chunkZ = pos.getZ() >> 4;
        space.setChunkForced(chunkX, chunkZ, true);
        List<String> log = new ArrayList<>();
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            block(server, space, pos, LEVEL, log);
            helper.runAfterDelay(10, () -> {
                log.addAll(command(server, space, pos, "sable assemble connected " + pos.getX() + " " + pos.getY() + " " + pos.getZ()));
                helper.runAfterDelay(1, () -> {
                    nameShip(server, space, pos);
                    ServerSubLevel ship = shipNamed(space, pos);
                    helper.assertTrue(ship != null, "the vessel was not built: " + log);
                    helper.assertTrue(ShipTickets.hold(space, ship, RESTART_HOLDER), "the ticket was refused");
                    space.setChunkForced(chunkX, chunkZ, false);
                    AeronauticsGameTests.whenAboardTicks(helper, space, pos, 5, () -> {
                        HelmBlockEntity helm = AeronauticsGameTests.helmOf(helper, space, pos);
                        BlockPos at = helm.getBlockPos();
                        for (Spot spot : LEVEL) {
                            AbstractThrusterBlockEntity thruster = (AbstractThrusterBlockEntity) space.getBlockEntity(spot.from(at));
                            thruster.setControlMode(AbstractThrusterBlockEntity.ControlMode.NORMAL);
                            thruster.setDigitalInput(OLD_INPUT);
                        }
                        HelmPeripheral peripheral = new HelmPeripheral();
                        CCPeripheralGameTests.TestComputer computer = new CCPeripheralGameTests.TestComputer("back");
                        try {
                            peripheral.setInput(helm, computer, 1, 0, 0, 0, 0, 0);
                        } catch (LuaException e) {
                            helper.fail("the script was refused: " + e.getMessage());
                            return;
                        }
                        helper.runAfterDelay(SAVE_AFTER, () -> {
                            int saved = helm.saveWithoutMetadata(space.registryAccess()).getList("propulsion_taken", Tag.TAG_COMPOUND).size();
                            boolean opened = false;
                            for (Spot spot : LEVEL) {
                                AbstractThrusterBlockEntity thruster = (AbstractThrusterBlockEntity) space.getBlockEntity(spot.from(at));
                                opened |= mode(space, thruster) == PERIPHERAL && input(space, thruster) > 0.5f;
                            }
                            double speed = speed(space, pos);
                            helper.assertTrue(peripheral.hasControl(helm, computer) && opened && saved == 2 && speed > 1.0,
                                    "the script did not fly the vessel on its Propulsion thrusters before the save: control " + peripheral.hasControl(helm, computer)
                                            + ", saved list " + saved + String.format(Locale.ROOT, ", %.2f b/s,", speed) + states(space, at, LEVEL));
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /**
     * After: the vessel is back moving, its script lost and its Helm holding. The Helm must set its two thrusters to {@code PERIPHERAL}
     * again (they loaded {@code NORMAL}) and bring the vessel to rest on them; a Helm that only commanded their inputs would hold nothing,
     * and the vessel would drift on for good. It stops in about 60 ticks; the wait ends at 200, well before the 300th tick after the
     * restart, from which on this server the vessel's blocks stopped ticking while Sable still moved it (seen on 2026-11-16).
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aVesselSavedMidFlightIsHeldOnItsPropulsionAfterRestart(GameTestHelper helper) {
        BlockPos pos = RESTART_SPOT;
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        // How fast it loaded, read as soon as the test sees it: the Helm has been stopping it since it loaded (see SAVE_AFTER).
        StationGameTests.whenShip(helper, space, "vr_test_" + pos.getX(), true, 40, () -> {
            double loaded = speed(space, pos);
            AeronauticsGameTests.whenAboardTicks(helper, space, pos, 5, () -> {
                HelmBlockEntity helm = AeronauticsGameTests.helmOf(helper, space, pos);
                if (loaded < 1.0 || helm.script() != null) {
                    finish(helper, server, space, pos, String.format(Locale.ROOT,
                            "the vessel did not load moving and its script lost: %.2f b/s, script %s", loaded, helm.script()));
                    return;
                }
                untilHeld(helper, server, space, pos, helm, loaded, false, 200);
            });
        });
    }

    /**
     * Waits, a tick at a time, for the restart test's Helm to have taken its thrusters again and brought the vessel below 0.05 b/s; fails
     * when {@code ticksLeft} runs out. Each wait is a new task, as {@code GameTestInfo} keys tasks by the {@code Runnable}.
     */
    private static void untilHeld(GameTestHelper helper, MinecraftServer server, ServerLevel space, BlockPos pos, HelmBlockEntity helm,
                                  double loaded, boolean retaken, int ticksLeft) {
        BlockPos at = helm.getBlockPos();
        boolean taken = retaken;
        for (Spot spot : LEVEL) {
            taken |= space.getBlockEntity(spot.from(at)) instanceof AbstractThrusterBlockEntity thruster && mode(space, thruster) == PERIPHERAL;
        }
        double speed = speed(space, pos);
        if (taken && speed < 0.05) {
            finish(helper, server, space, pos, null);
        } else if (ticksLeft <= 0) {
            finish(helper, server, space, pos, String.format(Locale.ROOT, "the Helm did not hold its vessel on Propulsion's thrusters after the restart:"
                    + " loaded at %.2f b/s, %.2f b/s now, spin %.3f rad/s, taken again %b, list %d,%s", loaded, speed, spin(space, pos), taken, helm.propulsionTaken(), states(space, at, LEVEL)));
        } else {
            boolean seen = taken;
            helper.runAfterDelay(1, () -> untilHeld(helper, server, space, pos, helm, loaded, seen, ticksLeft - 1));
        }
    }

    /** Ends the restart test: the ticket and the vessel go, then it passes, or fails with {@code failure}. */
    private static void finish(GameTestHelper helper, MinecraftServer server, ServerLevel space, BlockPos pos, @javax.annotation.Nullable String failure) {
        ServerSubLevel ship = shipNamed(space, pos);
        if (ship != null) {
            ShipTickets.release(space, ship, RESTART_HOLDER);
        }
        removeShip(server, space, pos);
        if (failure == null) {
            helper.succeed();
        } else {
            helper.fail(failure);
        }
    }

    /** How fast the test vessel at {@code pos} turns, in radians a second; 0 when it is not there. */
    private static double spin(ServerLevel space, BlockPos pos) {
        ServerSubLevel ship = shipNamed(space, pos);
        RigidBodyHandle body = ship == null ? null : RigidBodyHandle.of(ship);
        return body == null || !body.isValid() ? 0.0 : body.getAngularVelocity(new Vector3d()).length();
    }

    /** How fast the test vessel at {@code pos} goes, in blocks a second; 0 when it is not there. */
    private static double speed(ServerLevel space, BlockPos pos) {
        ServerSubLevel ship = shipNamed(space, pos);
        RigidBodyHandle body = ship == null ? null : RigidBodyHandle.of(ship);
        return body == null || !body.isValid() ? 0.0 : body.getLinearVelocity(new Vector3d()).length();
    }

    /** The takeover test's vessel, not yet assembled: a keel north to south, a Helm facing north on it, and a creative thruster at each spot. */
    private static void keel(MinecraftServer server, ServerLevel space, BlockPos pos, List<Spot> spots, List<String> log) {
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        log.addAll(command(server, space, pos, "fill " + x + " " + y + " " + (z - 3) + " " + x + " " + y + " " + (z + 1) + " minecraft:stone"));
        build(server, space, pos, pos.above(), spots, log);
    }

    /**
     * The restart test's vessel, not yet assembled: a block of stone 3 by 3 across and 5 long north to south, the Helm facing north in the
     * middle of it, and a creative thruster at each spot. As heavy as the spike's: on the keel a creative thruster changed the speed by 3 b/s
     * a tick against its ten ticks of spooling, and the hold swung about rest by 10 b/s for good.
     */
    private static void block(MinecraftServer server, ServerLevel space, BlockPos pos, List<Spot> spots, List<String> log) {
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        log.addAll(command(server, space, pos, "fill " + (x - 1) + " " + (y - 1) + " " + (z - 3) + " " + (x + 1) + " " + (y + 1) + " " + (z + 1) + " minecraft:stone"));
        build(server, space, pos, pos, spots, log);
    }

    /** The Helm, facing north, at {@code helm}, and a creative thruster at each spot from it. */
    private static void build(MinecraftServer server, ServerLevel space, BlockPos pos, BlockPos helm, List<Spot> spots, List<String> log) {
        log.addAll(command(server, space, pos, "setblock " + helm.getX() + " " + helm.getY() + " " + helm.getZ() + " void_reclaimer:helm[facing=north]"));
        for (Spot spot : spots) {
            BlockPos at = spot.from(helm);
            log.addAll(command(server, space, pos, "setblock " + at.getX() + " " + at.getY() + " " + at.getZ()
                    + " createpropulsion:creative_thruster[facing=" + spot.facing() + "]"));
        }
    }

    /**
     * {@code debug propulsion}: a Helm whose saved list holds three thrusters (one standing there, deaf as the Helm left it; one where
     * no thruster is; one in a chunk that is not loaded) lists them with where each stands, {@code forget 0} gives the standing one back
     * to its old mode and input and drops it, and {@code forget} alone forgets the other two without touching anything. No ship: the
     * list is the Helm's saved one, as a Helm broken in flight leaves it.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theDebugPropulsionListsWhatAHelmTookAndForgetsIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(128_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            space.setBlock(pos, ModBlocks.HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.NORTH), 3);
            BlockPos stands = pos.offset(0, -1, 2);
            space.setBlock(stands, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("createpropulsion:creative_thruster"))
                    .defaultBlockState(), 3);
            if (!(space.getBlockEntity(pos) instanceof HelmBlockEntity helm)
                    || !(space.getBlockEntity(stands) instanceof AbstractThrusterBlockEntity thruster)) {
                helper.fail("no Helm at " + pos + " or no Propulsion thruster at " + stands);
                return;
            }
            // As a Helm that flew it leaves it: taken, deaf to redstone, at 0; the old mode and input waiting on the list.
            thruster.setControlMode(AbstractThrusterBlockEntity.ControlMode.PERIPHERAL);
            thruster.setDigitalInput(0f);
            int normal = AbstractThrusterBlockEntity.ControlMode.NORMAL.ordinal();
            CompoundTag tag = helm.saveWithFullMetadata(space.registryAccess());
            tag.put("propulsion_taken", PropulsionThrusters.save(List.of(
                    new PropulsionThrusters.Taken(new BlockPos(0, -1, 2), normal, OLD_INPUT),
                    new PropulsionThrusters.Taken(new BlockPos(4, -1, 2), normal, 0.5f),
                    new PropulsionThrusters.Taken(new BlockPos(0, -1, 3_200), normal, 1f))));
            helm.loadWithComponents(tag, space.registryAccess());
            String at = pos.getX() + " " + pos.getY() + " " + pos.getZ();
            List<String> listed = command(server, space, pos, "void_reclaimer debug propulsion at " + at);
            String all = String.join("\n", listed);
            List<PropulsionReadout.Row> rows = helm.propulsionRows(space);
            if (rows.size() != 3 || rows.get(0).state() != PropulsionReadout.State.THERE || !"peripheral".equals(rows.get(0).nowMode())
                    || !"normal".equals(rows.get(0).oldMode()) || rows.get(0).oldInput() != OLD_INPUT
                    || rows.get(1).state() != PropulsionReadout.State.GONE || rows.get(2).state() != PropulsionReadout.State.UNLOADED) {
                helper.fail("the Helm's list did not read there, gone and unloaded: " + rows + "; the command said " + all);
                return;
            }
            if (!all.contains("taken 3 Propulsion thrusters") || !all.contains("now peripheral at 0%")) {
                helper.fail("the command did not list the three thrusters: " + all);
                return;
            }
            int[] first = helm.forgetPropulsion(space, 0);
            boolean back = mode(space, thruster) == normal && input(space, thruster) == OLD_INPUT;
            if (first[0] != 1 || first[1] != 0 || !back || helm.propulsionTaken() != 2) {
                helper.fail("forget 0 gave back " + first[0] + " and dropped " + first[1] + ", the thruster is now mode " + mode(space, thruster)
                        + " input " + input(space, thruster) + ", " + helm.propulsionTaken() + " left on the list");
                return;
            }
            List<String> forgot = command(server, space, pos, "void_reclaimer debug propulsion at " + at + " forget");
            if (helm.propulsionTaken() != 0 || !String.join("\n", forgot).contains("forgot 2 more")) {
                helper.fail("forget did not drop the other two: " + helm.propulsionTaken() + " left; the command said " + forgot);
                return;
            }
            helper.succeed();
        });
    }

    /** How much speed, in blocks a second, the dead-man test's vessel may gain over 30 ticks with nothing aboard ticking: none, but for noise. */
    private static final double GAINED = 0.5;

    /**
     * The dead-man timeout (the owner's answer of 2026-11-16, {@link PropulsionThrusters#DEAD_MAN_TICKS}): a taken thruster whose Helm
     * has stopped flying it stops pushing, even while nothing aboard ticks. The restart test's block of stone, its Helm's two thrusters
     * taken by a pilot's W and one opened; then the Helm and both thrusters lose their tickers and stay in place, as when a vessel's
     * chunks stop ticking while Sable still moves it (after a restart on the GameTest server the open thruster sped one to 200 b/s).
     * The vessel must stop gaining speed. When the thrusters tick again the open one goes to input 0, still taken and deaf to redstone;
     * when the Helm ticks again, its pilot gone, it gives both back to their old mode.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aTakenThrusterStopsWhenItsHelmStopsTicking(GameTestHelper helper) {
        BlockPos pos = new BlockPos(129_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        for (int chunks = 0; chunks <= 8; chunks++) {
            space.setChunkForced(pos.getX() >> 4, (pos.getZ() >> 4) - chunks, true);
        }
        List<String> log = new ArrayList<>();
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            block(server, space, pos, LEVEL, log);
            helper.runAfterDelay(10, () -> {
                log.addAll(command(server, space, pos, "sable assemble connected " + pos.getX() + " " + pos.getY() + " " + pos.getZ()));
                nameShip(server, space, pos);
                AeronauticsGameTests.whenAboardTicks(helper, space, pos, 5, () -> {
                    HelmBlockEntity helm = AeronauticsGameTests.helmOf(helper, space, pos);
                    BlockPos at = helm.getBlockPos();
                    List<AbstractThrusterBlockEntity> thrusters = new ArrayList<>();
                    for (Spot spot : LEVEL) {
                        if (!(space.getBlockEntity(spot.from(at)) instanceof AbstractThrusterBlockEntity thruster)) {
                            removeShip(server, space, pos);
                            helper.fail("no Propulsion thruster at " + spot + " from the Helm at " + at + "; setup: " + log);
                            return;
                        }
                        thrusters.add(thruster);
                    }
                    ServerPlayer player = AeronauticsGameTests.pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.of(
                            true, false, false, false, false, false, false, false, false, false, false, false));
                    helper.runAfterDelay(25, () -> {
                        String flying = states(space, at, LEVEL);
                        double flyingSpeed = speed(space, pos);
                        AbstractThrusterBlockEntity open = thrusters.stream().filter(t -> input(space, t) > 0.5f).findFirst().orElse(null);
                        if (open == null || flyingSpeed < 0.3 || helm.propulsionTaken() != 2) {
                            removeShip(server, space, pos);
                            TestPlayers.remove(player);
                            helper.fail(String.format(Locale.ROOT, "the Helm did not fly its Propulsion thrusters: taken %d, %.2f b/s, %s; setup: %s",
                                    helm.propulsionTaken(), flyingSpeed, flying, log));
                            return;
                        }
                        // From here nothing aboard ticks, while Sable still moves the vessel.
                        stall(space, helm);
                        thrusters.forEach(thruster -> stall(space, thruster));
                        helper.runAfterDelay(10, () -> {
                            double lapsed = speed(space, pos);
                            helper.runAfterDelay(30, () -> {
                                double later = speed(space, pos);
                                // A thruster that ticked would have gone to 0: still open, it did not.
                                boolean stalled = input(space, open) > 0.5f;
                                thrusters.forEach(thruster -> tickAgain(space, thruster));
                                helper.runAfterDelay(5, () -> {
                                    String quiet = states(space, at, LEVEL);
                                    boolean zeroed = thrusters.stream().allMatch(t -> input(space, t) == 0f && mode(space, t) == PERIPHERAL);
                                    int takenQuiet = helm.propulsionTaken();
                                    player.stopRiding();
                                    tickAgain(space, helm);
                                    helper.runAfterDelay(5, () -> {
                                        String after = states(space, at, LEVEL);
                                        int normal = AbstractThrusterBlockEntity.ControlMode.NORMAL.ordinal();
                                        boolean back = helm.propulsionTaken() == 0 && thrusters.stream().allMatch(t -> mode(space, t) == normal);
                                        removeShip(server, space, pos);
                                        TestPlayers.remove(player);
                                        String speeds = String.format(Locale.ROOT, "%.2f b/s when it stalled, %.2f ten ticks on, %.2f thirty after that",
                                                flyingSpeed, lapsed, later);
                                        if (!stalled) {
                                            helper.fail("the test's stall did not hold: the open thruster ticked; " + speeds);
                                        } else if (later - lapsed > GAINED) {
                                            helper.fail("the vessel kept gaining speed with its Helm stalled: " + speeds + "; flying " + flying);
                                        } else if (!zeroed || takenQuiet != 2) {
                                            helper.fail("the thrusters, ticking again with their Helm stalled, did not go to 0 still taken: taken "
                                                    + takenQuiet + "," + quiet + "; flying " + flying);
                                        } else if (!back) {
                                            helper.fail("the Helm, ticking again with no pilot, did not give its thrusters back: taken "
                                                    + helm.propulsionTaken() + "," + after);
                                        } else {
                                            helper.succeed();
                                        }
                                    });
                                });
                            });
                        });
                    });
                });
            });
        });
    }

    /**
     * A taken thruster that leaves its Helm's list (broken, merged into another's multiblock, or no longer a thruster) loses its dead-man
     * stamp ({@code n1116r-deadman-merged-part}), so nothing counts it as taken with no Helm to fly it. A lone ion thruster stands in for
     * one the Helm no longer flies: stamped, on the list, and not among the offsets flown this tick.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aThrusterThatLeavesTheHelmsListLosesItsStamp(GameTestHelper helper) {
        BlockPos helm = new BlockPos(129_600, 80, 6_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, helm, 1, () -> {
            // A Helm facing north: its frame is the level's.
            BlockPos offset = new BlockPos(2, 0, 0);
            BlockPos at = helm.offset(offset);
            space.setBlock(at, ionThruster(), 3);
            if (!(space.getBlockEntity(at) instanceof AbstractThrusterBlockEntity thruster)) {
                helper.fail("no Propulsion thruster placed at " + at);
                return;
            }
            try {
                ((PropulsionThrusters.Stamped) thruster).void_reclaimer$setFlownAt(space.getGameTime());
                List<PropulsionThrusters.Taken> taken = new ArrayList<>(List.of(new PropulsionThrusters.Taken(offset, 0, 0f)));
                boolean changed = PropulsionThrusters.dropGone(space, helm, Direction.NORTH, taken, Set.of());
                long stamp = ((PropulsionThrusters.Stamped) thruster).void_reclaimer$flownAt();
                helper.assertTrue(changed && taken.isEmpty(), "the thruster no longer flown stayed on the list: " + taken);
                helper.assertTrue(stamp == PropulsionThrusters.NOT_TAKEN, "the thruster that left the list kept its stamp, " + stamp);
                helper.succeed();
            } finally {
                space.removeBlock(at, false);
            }
        });
    }

    /**
     * What the dead-man counts as lapsed ({@link PropulsionThrusters#lapsed}), by hand on a lone ion thruster with no Helm and no ship:
     * the {@code PERIPHERAL} check, which the other dead-man tests run only on its true path. A thruster lapses only when its stamp is
     * more than {@link PropulsionThrusters#DEAD_MAN_TICKS} old and it is still in {@code PERIPHERAL}. One a computer flies (never
     * stamped) and one a Helm stamped and something put back to {@code NORMAL} are left alone, and the dead-man's tick start
     * ({@link PropulsionThrusters#deadMan}) leaves the second one's input where it was; the same stamp on the thruster in
     * {@code PERIPHERAL} lapses it and takes its input to 0. A stamp exactly {@code DEAD_MAN_TICKS} old has not lapsed, one tick older
     * has. Every case is set and read in one tick, before the thruster ticks and takes its input from redstone.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theDeadManLapsesOnlyAStampedThrusterStillInPeripheralMode(GameTestHelper helper) {
        BlockPos at = new BlockPos(129_600, 80, 6_200);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, at, 1, () -> {
            space.setBlock(at, ionThruster(), 3);
            if (!(space.getBlockEntity(at) instanceof AbstractThrusterBlockEntity thruster)) {
                helper.fail("no Propulsion thruster placed at " + at);
                return;
            }
            boolean computers, normal, peripheral, exactly, oneOver;
            float normalBefore, normalAfter, peripheralBefore, peripheralAfter;
            long now;
            try {
                PropulsionThrusters.Stamped stamped = (PropulsionThrusters.Stamped) thruster;
                now = space.getGameTime();
                long old = now - 10L * PropulsionThrusters.DEAD_MAN_TICKS;
                // A computer's thruster: PERIPHERAL, open, and no Helm ever stamped it.
                thruster.setControlMode(AbstractThrusterBlockEntity.ControlMode.PERIPHERAL);
                thruster.setDigitalInput(1f);
                computers = PropulsionThrusters.lapsed(thruster);
                // A Helm's stamp, long ago, on a thruster that is back in NORMAL mode.
                stamped.void_reclaimer$setFlownAt(old);
                thruster.setControlMode(AbstractThrusterBlockEntity.ControlMode.NORMAL);
                thruster.setDigitalInput(1f);
                normalBefore = input(space, thruster);
                normal = PropulsionThrusters.lapsed(thruster);
                PropulsionThrusters.deadMan(thruster);
                normalAfter = input(space, thruster);
                // The same stamp, the thruster still PERIPHERAL.
                thruster.setControlMode(AbstractThrusterBlockEntity.ControlMode.PERIPHERAL);
                thruster.setDigitalInput(1f);
                peripheralBefore = input(space, thruster);
                peripheral = PropulsionThrusters.lapsed(thruster);
                stamped.void_reclaimer$setFlownAt(now - PropulsionThrusters.DEAD_MAN_TICKS);
                exactly = PropulsionThrusters.lapsed(thruster);
                stamped.void_reclaimer$setFlownAt(now - PropulsionThrusters.DEAD_MAN_TICKS - 1);
                oneOver = PropulsionThrusters.lapsed(thruster);
                stamped.void_reclaimer$setFlownAt(old);
                PropulsionThrusters.deadMan(thruster);
                peripheralAfter = input(space, thruster);
            } finally {
                space.removeBlock(at, false);
            }
            String seen = String.format(Locale.ROOT, "at game time %d: a computer's %b; NORMAL %b, input %.1f then %.1f; PERIPHERAL %b, input %.1f then %.1f;"
                            + " stamp %d old %b, %d old %b", now, computers, normal, normalBefore, normalAfter, peripheral, peripheralBefore, peripheralAfter,
                    PropulsionThrusters.DEAD_MAN_TICKS, exactly, PropulsionThrusters.DEAD_MAN_TICKS + 1, oneOver);
            helper.assertTrue(normalBefore == 1f && peripheralBefore == 1f, "the test's setup did not open the thruster: " + seen);
            helper.assertTrue(!computers, "the dead-man lapsed a thruster no Helm stamped, which a computer flies: " + seen);
            helper.assertTrue(!normal && normalAfter == 1f, "the dead-man lapsed a stamped thruster that is no longer in PERIPHERAL mode: " + seen);
            helper.assertTrue(peripheral && peripheralAfter == 0f, "the dead-man did not lapse an old stamp on a thruster in PERIPHERAL mode: " + seen);
            helper.assertTrue(!exactly && oneOver, "the dead-man's age limit is not 'more than DEAD_MAN_TICKS': " + seen);
            helper.succeed();
        });
    }

    /**
     * The dead-man leaves a thruster in a removed ship's lingering plot alone ({@code n1116r-deadman-lingering}): its change of input
     * would send a block update there, which Sable refuses. A lapsed ion thruster aboard a deck; the deck is removed, and the thruster's
     * tick start ({@link PropulsionThrusters#deadMan}) is called by hand in the plot left behind, as a plot that ticked on would call it:
     * nothing throws and its input stays.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theDeadManLeavesAThrusterInAGoneShipsPlotAlone(GameTestHelper helper) {
        BlockPos pos = new BlockPos(129_600, 80, 6_100);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> level.setBlock(top, ionThruster(), 3));
            boolean removed = false;
            try {
                AbstractThrusterBlockEntity aboard = null;
                for (BlockPos at : Ships.blocksOf(space, deck.ship())) {
                    if (space.getBlockEntity(at) instanceof AbstractThrusterBlockEntity found) {
                        aboard = found;
                    }
                }
                helper.assertTrue(aboard != null, "no Propulsion thruster aboard the deck");
                AbstractThrusterBlockEntity thruster = aboard;
                thruster.setControlMode(AbstractThrusterBlockEntity.ControlMode.PERIPHERAL);
                thruster.setDigitalInput(1f);
                ((PropulsionThrusters.Stamped) thruster).void_reclaimer$setFlownAt(space.getGameTime() - 10L * PropulsionThrusters.DEAD_MAN_TICKS);
                helper.assertTrue(PropulsionThrusters.lapsed(thruster), "the stamped thruster aboard is not lapsed: mode "
                        + mode(space, thruster) + ", input " + input(space, thruster) + ", controller " + thruster.isController());
                deck.remove(space);
                removed = true;
                // In the same tick: in a full run another test's new ship can take the freed plot a few ticks later.
                BlockPos at = thruster.getBlockPos();
                helper.assertTrue(Ships.lingering(space, at), "the removed deck's plot is not lingering at " + at);
                try {
                    PropulsionThrusters.deadMan(thruster);
                } catch (RuntimeException e) {
                    helper.fail("the dead-man changed a thruster in a gone ship's plot: " + e);
                    return;
                }
                helper.assertTrue(input(space, thruster) == 1f, "the dead-man set a thruster in a gone ship's plot to " + input(space, thruster));
                helper.succeed();
            } finally {
                if (!removed) {
                    deck.remove(space);
                }
            }
        });
    }

    /** Create Propulsion's ion thruster, by id. */
    private static net.minecraft.world.level.block.state.BlockState ionThruster() {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("createpropulsion", "ion_thruster")).defaultBlockState();
    }

    /** Takes {@code entity}'s ticker away and leaves it in place, as when its chunk stops ticking. */
    private static void stall(ServerLevel space, net.minecraft.world.level.block.entity.BlockEntity entity) {
        ((com.voidreclaimer.mixin.LevelChunkInvoker) space.getChunkAt(entity.getBlockPos())).void_reclaimer$removeBlockEntityTicker(entity.getBlockPos());
    }

    /** Gives {@code entity} its ticker back after {@link #stall}. */
    private static void tickAgain(ServerLevel space, net.minecraft.world.level.block.entity.BlockEntity entity) {
        ((com.voidreclaimer.mixin.LevelChunkInvoker) space.getChunkAt(entity.getBlockPos())).void_reclaimer$updateBlockEntityTicker(entity);
    }

    /** {@code PERIPHERAL}'s ordinal, as Propulsion saves a thruster's mode. */
    private static final int PERIPHERAL = AbstractThrusterBlockEntity.ControlMode.PERIPHERAL.ordinal();

    /** A thruster's mode as Propulsion saves it (it has no getter): the ordinal of its {@code ControlMode}. */
    private static int mode(ServerLevel space, AbstractThrusterBlockEntity thruster) {
        return thruster.saveWithoutMetadata(space.registryAccess()).getInt("ControlMode");
    }

    /** A thruster's digital input as Propulsion saves it. */
    private static float input(ServerLevel space, AbstractThrusterBlockEntity thruster) {
        return thruster.saveWithoutMetadata(space.registryAccess()).getFloat("DigitalInput");
    }

    /** Each thruster's mode and input, for a failure. */
    private static String states(ServerLevel space, BlockPos helm, List<Spot> spots) {
        StringBuilder out = new StringBuilder();
        for (Spot spot : spots) {
            out.append(spot.computers() ? " computer's " : " Helm's ").append(spot.facing());
            if (space.getBlockEntity(spot.from(helm)) instanceof AbstractThrusterBlockEntity thruster) {
                out.append(String.format(Locale.ROOT, " mode %d input %.2f", mode(space, thruster), input(space, thruster)));
            } else {
                out.append(" gone");
            }
        }
        return out.toString();
    }

    /** One tick of the Helm's hold, as {@code HelmBlockEntity} runs it with the dampener on and no keys, toward {@link #HELD} along +x. */
    private static void step(GameTestHelper helper, MinecraftServer server, ServerLevel space, BlockPos pos, Hold hold, List<String> log) {
        RigidBodyHandle body = RigidBodyHandle.of(hold.ship);
        if (hold.ship.isRemoved() || body == null || !body.isValid() || hold.ship.getMassTracker() == null) {
            hold.done = true;
            helper.fail("lost the ship after " + hold.ticks + " ticks of the hold; " + hold.trace);
            return;
        }
        Quaterniond toShip = new Quaterniond(Ships.orientation(hold.ship)).conjugate();
        Vector3d world = body.getLinearVelocity(new Vector3d());
        Vector3d velocity = toShip.transform(new Vector3d(world));
        Vector3d spin = toShip.transform(body.getAngularVelocity(new Vector3d()));
        Vector3d drift = new Vector3d(velocity).sub(toShip.transform(new Vector3d(HELD, 0, 0)));
        List<ThrustAllocator.Thruster> model = new ArrayList<>();
        for (AbstractThrusterBlockEntity thruster : hold.thrusters) {
            BlockPos at = thruster.getBlockPos();
            // The allocator opens a thruster by how its push serves the force asked for; its full force only weighs a turn, and none is asked.
            model.add(new ThrustAllocator.Thruster(new Vector3d(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5),
                    new Vector3d(thruster.getThrustDirectionLocal()).normalize(), 1.0));
        }
        Vector3d[] axes = HelmBlockEntity.axes(Direction.EAST);
        ThrustAllocator.Frame frame = new ThrustAllocator.Frame(axes[0], axes[1], axes[2], new Vector3d(hold.ship.getMassTracker().getCenterOfMass()));
        Vector3d[] request = ThrustAllocator.holdRequest(frame, PilotAxes.NONE, drift, spin, true, false, HelmBlockEntity.HOLD_DEADBAND, HelmBlockEntity.HOLD_RAMP);
        double[] throttles = ThrustAllocator.throttles(model, frame, request[0], new Vector3d());
        for (int i = 0; i < throttles.length; i++) {
            hold.thrusters.get(i).setDigitalInput((float) throttles[i]);
        }
        hold.speeds[hold.ticks] = world.x();
        if (hold.ticks % 5 == 0) {
            hold.trace.append(String.format(Locale.ROOT, " t%d v%.3f", hold.ticks, world.x()));
            for (int i = 0; i < throttles.length; i++) {
                AbstractThrusterBlockEntity thruster = hold.thrusters.get(i);
                hold.trace.append(String.format(Locale.ROOT, " [%.2f>%.2f %.1fkN]", throttles[i], thruster.getEffectiveThrottle(),
                        thruster.getCurrentThrust() / PropulsionConfig.getThrustUnitsPerKnOrDefault()));
            }
        }
        hold.ticks++;
        if (hold.ticks < HOLD_TICKS) {
            return;
        }
        hold.done = true;
        for (AbstractThrusterBlockEntity thruster : hold.thrusters) {
            thruster.setDigitalInput(0f);
            thruster.setControlMode(AbstractThrusterBlockEntity.ControlMode.NORMAL);
        }
        double mass = hold.ship.getMassTracker().getMass();
        removeShip(server, space, pos);
        double most = 0.0;
        double worst = 0.0;
        for (int tick = 0; tick < HOLD_TICKS; tick++) {
            most = Math.max(most, hold.speeds[tick]);
            if (tick >= HOLD_TICKS - LAST) {
                worst = Math.max(worst, Math.abs(hold.speeds[tick] - HELD));
            }
        }
        String summary = String.format(Locale.ROOT, "held %.1f b/s on a ship of mass %.1f: fastest %.3f, worst over the last %d ticks %.3f off",
                HELD, mass, most, LAST, worst);
        // The measurement the next i100 step builds on, kept in the log whether it passes or not.
        VoidReclaimer.LOGGER.info("PROPULSION_HOLD {};{}", summary, hold.trace);
        if (worst > SETTLED) {
            helper.fail("the Helm's hold did not settle on Propulsion's thrusters: " + summary + ";" + hold.trace + "; setup: " + log);
        } else {
            helper.succeed();
        }
    }
}
