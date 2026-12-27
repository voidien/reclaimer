package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHolePull;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.compat.functions.HelmFunctions;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.PilotAxes;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.balance.ShipBalance;
import com.voidreclaimer.ship.balance.ShipBalances;
import com.voidreclaimer.space.OrbitMath;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** The Helm on a CC: Tweaked computer: {@link HelmFunctions}, and the functions that need CC itself. */
public final class HelmPeripheral extends HelmFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("helm").toString();
    }

    /**
     * Asks for the events of this Helm's ship on the calling computer: {@code vr_ship_hit}, {@code vr_ship_crash}, {@code vr_ship_rested}
     * and {@code vr_ship_resumed}, for the Helm's own {@code vr_pilot_seated}, {@code vr_pilot_left} and {@code vr_autopilot_done}, and for
     * {@code vr_black_hole_found}, which the listening Helms of the finder's own vessel hear ({@link CCEventBridge}).
     * False if it was listening already. Not kept over a restart of the computer or the server. A Helm that is not built into a ship
     * hears nothing of a ship. A ship a Docking Clamp or a hangar pad holds already, whose {@code vr_docked} or {@code vr_hangar_parked} the
     * computer did not get, tells the one that starts listening {@code vr_docked_here}: the station's name and the clamp's middle in the
     * world (x, y, z).
     */
    @LuaFunction
    public final boolean listen(HelmBlockEntity block, IComputerAccess computer) {
        Level level = block.getLevel();
        boolean docking = level != null && (ListeningComputers.holds(level, block.getBlockPos(), CCEventBridge.DOCKED)
                || ListeningComputers.holds(level, block.getBlockPos(), CCEventBridge.HANGAR_PARKED));
        boolean added = ListeningComputers.listen(block, computer);
        if (added && !docking && level instanceof ServerLevel server) {
            // Told a tick later, from the server's thread, which reads the ship and its clamp: an event queued while this call waits on the
            // main thread would be thrown away by CC (a computer waiting on a task keeps only that task's answer), so listen stays a plain function.
            server.getServer().execute(() -> {
                var clamp = block.holdingClamp();
                if (clamp != null) {
                    Vec3 at = Ships.worldCentre(server, clamp.dockedShip().holderPos());
                    ListeningComputers.tell(computer, CCEventBridge.DOCKED_HERE, CCEventBridge.stationName(server, clamp.dockedShip().holderPos()), at.x, at.y, at.z);
                }
            });
        }
        return added;
    }

    /** Ends {@link #listen} for the calling computer; false if it was not listening. */
    @LuaFunction
    public final boolean stopListening(HelmBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.stop(block, computer);
    }

    /**
     * Flies the vessel from the calling computer: the six axes a pilot has, each from -1 to 1 (a value outside is held to the range).
     * Positive is forward, right, up, roll right, nose up, turn left. The computer becomes this Helm's script, in place of any other, and
     * its input stands until it sets another or calls {@link #clearInput}. Thrust goes through the Helm's steering, the real thrusters,
     * their supplies and the speed cap, as a pilot's keys do. While a player sits at the Helm or a clamp holds the vessel the input is
     * not kept: set it again after ({@link #hasControl}).
     */
    @LuaFunction(mainThread = true)
    public final void setInput(HelmBlockEntity helm, IComputerAccess computer, double surge, double sway, double heave, double roll, double pitch,
                               double yaw) throws LuaException {
        double[] axes = {surge, sway, heave, roll, pitch, yaw};
        for (int i = 0; i < axes.length; i++) {
            if (Double.isNaN(axes[i])) {
                throw new LuaException("bad argument #" + (i + 1) + " (number expected, got nan)");
            }
        }
        helm.scriptInput(new AttachedComputer(computer), new PilotAxes(surge, sway, heave, roll, pitch, yaw));
    }

    /**
     * Turns the script's dampener on or off: on, the Helm stops the drift along every axis the script leaves at 0; off, the vessel
     * coasts. On when a computer first takes the Helm. Calling it takes the Helm too, with no axis touched.
     */
    @LuaFunction(mainThread = true)
    public final void setDampener(HelmBlockEntity helm, IComputerAccess computer, boolean on) {
        helm.scriptDampener(new AttachedComputer(computer), on);
    }

    /**
     * Turns the script's RCS lock on or off (the owner's answer of 2026-11-11): on, the Helm stops the spin about every turn axis the
     * script leaves at 0 and holds the heading; off, the vessel keeps its spin. On when a computer first takes the Helm. Calling it
     * takes the Helm too, with no axis touched.
     */
    @LuaFunction(mainThread = true)
    public final void setRcsLock(HelmBlockEntity helm, IComputerAccess computer, boolean on) {
        helm.scriptRcsLock(new AttachedComputer(computer), on);
    }

    /**
     * Autopilot: holds the nose along the way {@code (x, y, z)} in the world (any length; east is +x, up is +y, south is +z). The
     * calling computer becomes this Helm's script if it was not, and the command takes the place of any before it. The Helm's own
     * steering turns the vessel, no faster than it can stop, and holds it there; a turn axis the script sets with {@link #setInput}
     * is the script's while it is set. Stands until a command of another name, another computer taking the Helm, {@link #clearAutopilot},
     * {@link #clearInput}, a player taking the seat, a clamp taking the vessel, or the script's loss, each told as its end ({@code HelmAutopilotEndedEvent}, {@code vr_autopilot_done}): renew it, or anything else, within {@link #getScriptTimeout}. False when it is not kept: a player
     * sits at the Helm or a clamp holds the vessel. On no ship it is kept and nothing flies ({@link #hasControl} says false), as
     * with {@link #setInput}.
     */
    @LuaFunction(mainThread = true)
    public final boolean faceDirection(HelmBlockEntity helm, IComputerAccess computer, double x, double y, double z) throws LuaException {
        try {
            return helm.scriptAutopilot(new AttachedComputer(computer), com.voidreclaimer.ship.Autopilot.FaceDirection.of(x, y, z));
        } catch (IllegalArgumentException e) {
            throw new LuaException(e.getMessage());
        }
    }

    /**
     * Autopilot: keeps the nose along the way the vessel goes (prograde), as {@link #faceDirection} holds a fixed way. Slower than
     * 0.1 blocks a second the vessel is going nowhere and the command asks nothing (the script's RCS lock holds the heading, if on).
     * With the script's dampener on the Helm stops the drift, and so the turn: turn it off to coast nose first.
     */
    @LuaFunction(mainThread = true)
    public final boolean faceVelocity(HelmBlockEntity helm, IComputerAccess computer) {
        return helm.scriptAutopilot(new AttachedComputer(computer), new com.voidreclaimer.ship.Autopilot.FaceVelocity());
    }

    /**
     * Autopilot: keeps the Helm at a spot in the world. With no argument the spot is where the Helm is now; with three it is
     * {@code (x, y, z)}, as {@link #getPosition} reads it. The vessel goes there, no faster than its thrusters can stop from, and
     * stays: shoved, it comes back. The Helm's dampener does it, whatever the script set its own to, each of the ship's axes on its
     * own: an axis with no thruster both ways is not flown, only held still. Given again with no numbers it holds where the Helm is
     * then, so a script renews it with a hold setting or the three numbers. The heading is the script's (its RCS lock, its axes). A move axis the
     * script sets with {@link #setInput} is the script's while it is set. It never ends by itself; it stands and is renewed as
     * {@link #faceDirection} is, and answers false as it does.
     */
    @LuaFunction(mainThread = true)
    public final boolean holdPosition(HelmBlockEntity helm, IComputerAccess computer, Optional<Double> x, Optional<Double> y, Optional<Double> z) throws LuaException {
        com.voidreclaimer.ship.Autopilot.HoldPosition command;
        if (x.isEmpty() && y.isEmpty() && z.isEmpty()) {
            net.minecraft.world.phys.Vec3 here = helm.worldSpot();
            if (here == null) {
                return false;
            }
            command = new com.voidreclaimer.ship.Autopilot.HoldPosition(here.x, here.y, here.z);
        } else if (x.isPresent() && y.isPresent() && z.isPresent()) {
            try {
                command = new com.voidreclaimer.ship.Autopilot.HoldPosition(x.get(), y.get(), z.get());
            } catch (IllegalArgumentException e) {
                throw new LuaException(e.getMessage());
            }
        } else {
            throw new LuaException("holdPosition takes no numbers (here) or three (x, y, z)");
        }
        return helm.scriptAutopilot(new AttachedComputer(computer), command);
    }

    /**
     * Autopilot: keeps pace with the nearest other vessel in range, which the command keeps as its own ({@link #getAutopilot} names it;
     * {@link #matchNearestVessel} and {@link #getMatchedVessel} are the Helm's match, a different thing that neither makes nor ends the
     * command). The Helm's dampener holds the vessel to that one's velocity, whatever the script set its own to; an axis the script
     * sets with {@link #setInput} is the script's while it is set. It ends by itself when that vessel is out of range or gone
     * ({@code HelmAutopilotEndedEvent}, {@code vr_autopilot_done} to a listening computer); so it does when the script ends it or gives another command. False
     * with no vessel in range, on no ship, and when a command is not kept ({@link #faceDirection}).
     */
    @LuaFunction(mainThread = true)
    public final boolean matchVelocity(HelmBlockEntity helm, IComputerAccess computer) {
        return helm.scriptMatchVelocity(new AttachedComputer(computer));
    }

    /**
     * Autopilot: flies in to the nearest free Docking Clamp in range ({@link #getApproach} reads the way in) until it takes the vessel.
     * The Helm turns the nose to the nearest quarter turn of the station and the up to the station's, takes off the drift across and
     * closes at a speed that falls with the distance. The clamp is the command's until it ends. While the clamp would not take the
     * vessel (no redstone signal, its face blocked, the vessel not yet lined up, or just turned away as misaligned) it waits three
     * blocks out, for 30 seconds. It ends by itself {@code "docked"}, {@code "refused"} (a cell it would land in is taken),
     * {@code "not_ready"} (it waited there 600 ticks on end and the clamp was never ready) or {@code "out_of_range"}
     * (its clamp is out of range, gone, or took another vessel): {@code HelmAutopilotEndedEvent}, and
     * {@code vr_autopilot_done} to a listening computer; a docked vessel's computer was moved with it and started again, so {@code "docked"}
     * waits ten seconds at the Helm's new place for a computer to call {@link #listen} there. False
     * with no free clamp in range, on no ship, and when a command is not kept ({@link #faceDirection}).
     */
    @LuaFunction(mainThread = true)
    public final boolean approachDock(HelmBlockEntity helm, IComputerAccess computer) {
        return helm.scriptApproachDock(new AttachedComputer(computer));
    }

    /**
     * The gravity at the Helm, where its vessel has carried it, in shares of normal gravity: {@code x}, {@code y}, {@code z} along the world's
     * axes, {@code value} its length, and {@code sources}, each {@code {kind, from, x, y, z, value}} (as the Cortex's {@code getGravity()}).
     * Nil when the Helm has no place in the world.
     */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getGravity(HelmBlockEntity helm) {
        net.minecraft.world.phys.Vec3 here = helm.worldSpot();
        if (here == null || helm.getLevel() == null) {
            return null;
        }
        return CortexReadings.gravity(com.voidreclaimer.space.GravityAt.at(helm.getLevel(), here, null));
    }

    /**
     * The orbit of the Helm's vessel round the black hole that pulls it (item 14 of the CC track; the owner's go of 2026-11-14): the
     * one the HUD's readout and the pull name ({@link BlackHolePull#pulling}: the nearest across the plane, if its pull reaches the
     * vessel), and nil where none does or it is not found. The table has that black hole's {@code x},
     * {@code y}, {@code z} (its middle), {@code kind}, {@code edge} and {@code reach}, as {@link #getBlackHoles} gives them, and the
     * orbit the vessel would keep if nothing but the pull acted on it from now on (a thruster's push, or leaving the reach, changes it):
     * {@code distance} from the middle, {@code speed} and {@code radialSpeed} (negative while it falls in), {@code circularSpeed} and
     * {@code escapeSpeed} at that distance, {@code bound}, {@code eccentricity} and {@code periapsis}, the closest pass to the middle
     * (compare it with {@code edge}). A bound orbit also has {@code semiMajorAxis}, {@code apoapsis}, the farthest pass, and
     * {@code period}, the seconds a lap takes; one that is not bound has none of the three. Distances are in blocks and speeds in blocks
     * a second, in the world's frame, from the vessel's middle, as the pull takes it. A Helm that is not on a ship counts as still.
     */
    @Nullable
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getOrbit(HelmBlockEntity helm) {
        if (!(helm.getLevel() instanceof ServerLevel level)) {
            return null;
        }
        Vec3 at = helm.worldSpot();
        Vec3 speed = Vec3.ZERO;
        ServerSubLevel ship = Ships.shipAt(level, helm.getBlockPos());
        if (ship != null) {
            var middle = ship.logicalPose().position();
            at = new Vec3(middle.x(), middle.y(), middle.z());
            RigidBodyHandle body = RigidBodyHandle.of(ship);
            if (body != null && body.isValid()) {
                Vector3d moving = body.getLinearVelocity(new Vector3d());
                speed = new Vec3(moving.x, moving.y, moving.z);
            }
        }
        if (at == null) {
            return null;
        }
        // The black hole the HUD's readout and the pull name (n1211w-idea-one-pulling); nil while it is one not found.
        BlackHoles.Hole pulling = BlackHolePull.pulling(level, at);
        if (pulling == null || !BlackHoles.found(level, pulling.spot())) {
            return null;
        }
        Map<String, Object> row = OrbitReadings.row(pulling.kindId().toString(), pulling.centre(), pulling.edge(), pulling.reach(),
                pulling.innerBand(), pulling.workingBand(), OrbitMath.elements(pulling.strength(), pulling.centre(), at, speed));
        // Where the server says the vessel stands (black holes Phase 5): judged once a second with a few seconds' patience, so it can lag
        // the orbit's own numbers; left out until the server has judged the vessel, and for a Helm on no vessel.
        if (ship != null) {
            com.voidreclaimer.api.blackhole.VesselStanding.of(level, ship.getUniqueId())
                    .ifPresent(standing -> row.put("standing", standing.standing().name().toLowerCase(java.util.Locale.ROOT)));
        }
        return row;
    }

    /** Ends the calling computer's autopilot command: true if it had one. It keeps the Helm, its axes and its holds. */
    @LuaFunction(mainThread = true)
    public final boolean clearAutopilot(HelmBlockEntity helm, IComputerAccess computer) {
        return helm.clearAutopilot(new AttachedComputer(computer));
    }

    /** Lets go of the Helm: true if the calling computer was its script. The Helm is then empty (or parked, with its parking hold on). */
    @LuaFunction(mainThread = true)
    public final boolean clearInput(HelmBlockEntity helm, IComputerAccess computer) {
        return helm.clearScript(new AttachedComputer(computer));
    }

    /**
     * Whether the calling computer's input flies the vessel now: false when it is not this Helm's script (it never took it, or another
     * computer did since), while a player sits at the Helm, while a clamp holds the vessel, and for a Helm on no ship.
     */
    @LuaFunction(mainThread = true)
    public final boolean hasControl(HelmBlockEntity helm, IComputerAccess computer) {
        return helm.scriptFlies(new AttachedComputer(computer));
    }

    /**
     * What the Helm does when its script's computer is lost (shut down, moved, broken or cut off; the Helm looks once a second):
     * {@code "hold"}, the default, holds the vessel still as the parking hold would until a player sits or a script speaks again (input, a hold setting or an
     * autopilot command);
     * {@code "coast"} leaves the Helm empty, so the engines stop and the vessel keeps its speed. Saved with the Helm. A vessel saved
     * while a script flew it comes back as one that lost its script.
     */
    @LuaFunction(mainThread = true)
    public final void setOnScriptLoss(HelmBlockEntity helm, String mode) throws LuaException {
        switch (mode) {
            case "hold" -> helm.setCoastOnScriptLoss(false);
            case "coast" -> helm.setCoastOnScriptLoss(true);
            default -> throw new LuaException("bad argument #1 (\"hold\" or \"coast\" expected, got \"" + mode + "\")");
        }
    }

    /**
     * Gives the controls to the player named {@code name}, who sits in this Helm or at a Crew Station that works with it, whoever flies now.
     * True, or false and why: {@code "not_seated"}, {@code "already_flies"} or {@code "no_vessel"}.
     */
    @LuaFunction(mainThread = true)
    public final MethodResult giveControls(HelmBlockEntity helm, String name) {
        String refused = helm.controls().give(name);
        return refused == null ? MethodResult.of(true) : MethodResult.of(false, refused);
    }

    /**
     * What the vessel would meet along its motion, within ten seconds and 640 blocks (crash damage PR 5, the owner's answer of 2026-12-18),
     * or nil when nothing is ahead or it goes no faster than {@code crash.safeSpeed}, under which a hit breaks nothing:
     * {@code timeToImpact} (seconds, as it goes now), {@code closing} (blocks a second), {@code breakSpeed} (the speed that breaks the
     * softer of the vessel's block and what it meets; {@code math.huge} when neither breaks), {@code willBreak} and {@code block} (the id
     * of what it meets). It assumes what is ahead stands still. One look a tick for a vessel, however many scripts ask.
     */
    @Nullable
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getCollisionWarning(HelmBlockEntity helm) {
        if (!(helm.getLevel() instanceof ServerLevel server)) {
            return null;
        }
        var ship = Ships.shipAt(server, helm.getBlockPos());
        var closing = ship == null ? null : com.voidreclaimer.ship.ClosingWarning.lookOnce(server, ship);
        return closing == null ? null : ClosingTold.table(closing);
    }

    /** Names the vessel, docked or not; "" takes its name away. An error when it is on no vessel, or the name is too long. */
    @LuaFunction(mainThread = true)
    public final void setVesselName(HelmBlockEntity helm, String name) throws dan200.computercraft.api.lua.LuaException {
        int most = com.voidreclaimer.ship.identity.VesselRegister.NAME_LENGTH;
        if (name.strip().length() > most) {
            throw new dan200.computercraft.api.lua.LuaException("a name is at most " + most + " characters");
        }
        if (!helm.renameVessel(name)) {
            throw new dan200.computercraft.api.lua.LuaException("not on a vessel");
        }
    }

    /** Turns the vessel's transponder on or off. An error when it is on no vessel. */
    @LuaFunction(mainThread = true)
    public final void setTransponder(HelmBlockEntity helm, boolean on) throws dan200.computercraft.api.lua.LuaException {
        var entry = helm.vesselEntry();
        if (entry == null || !(helm.getLevel() instanceof net.minecraft.server.level.ServerLevel level)) {
            throw new dan200.computercraft.api.lua.LuaException("not on a vessel");
        }
        com.voidreclaimer.ship.identity.ShipRegistry.of(level.getServer()).setQuiet(entry, !on);
    }

    /**
     * The balance of the vessel the Helm is built into (docs/design/ui.md, "The balance view"), as the HUD Link Mk II's balance view shows
     * it, with no view or Mk II needed: its mass, centre of mass and each thruster's push line, and for each way it pushes, the combined
     * line, {@code offCentre} when the ship turns as it pushes that way. The fields: {@code BalanceReadings.table}, and
     * docs/CC_PERIPHERALS.md. Nil for a Helm on no vessel, and while Sable has no mass worked out for it. On the server's thread:
     * {@code ShipBalances.read} walks the ship's blocks and reads Sable's tracker.
     */
    @Nullable
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getBalance(HelmBlockEntity helm) {
        if (!(helm.getLevel() instanceof ServerLevel level)) {
            return null;
        }
        ServerSubLevel ship = Ships.shipAt(level, helm.getBlockPos());
        if (ship == null) {
            return null;
        }
        ShipBalance balance = ShipBalances.read(level, ship);
        return balance == null ? null : BalanceReadings.table(balance);
    }
}
