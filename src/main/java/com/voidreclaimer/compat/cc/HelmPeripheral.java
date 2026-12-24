package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHolePull;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.blockwear.WearCensus;
import com.voidreclaimer.ship.DockingApproach;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.PilotAxes;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.balance.ShipBalance;
import com.voidreclaimer.ship.balance.ShipBalances;
import com.voidreclaimer.ship.motion.ShipG;
import com.voidreclaimer.space.OrbitMath;
import com.voidreclaimer.station.DockingClampBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * Lua functions of the Helm (CC: Tweaked generic peripheral). A computer may fly the vessel ({@link #setInput}): it gives the six axes
 * a pilot has, the Helm's own steering does the rest, and a seated player always wins.
 */
public final class HelmPeripheral implements GenericPeripheral {
    private static final String[] MOVES = {"forward", "back", "right", "left", "up", "down"};
    private static final String[] TURNS = {"rollRight", "rollLeft", "noseUp", "noseDown", "yawLeft", "yawRight"};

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

    /** Where the Helm is in the world right now: {@code x}, {@code y}, {@code z}. The spot {@link #holdPosition} keeps. Nil in a ship's plot with the ship gone. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final Map<String, Double> getPosition(HelmBlockEntity helm) {
        net.minecraft.world.phys.Vec3 here = helm.worldSpot();
        if (here == null) {
            return null;
        }
        Map<String, Double> out = new LinkedHashMap<>();
        out.put("x", here.x);
        out.put("y", here.y);
        out.put("z", here.z);
        return out;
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
     * The black holes found so far in the Helm's level, nearest first (black holes Phase 3): for each, {@code x}, {@code y}, {@code z}
     * (its middle), {@code kind} (its kind's id), {@code edge} (its edge's radius), {@code reach} (how far out it pulls) and
     * {@code distance} from the Helm, all in blocks. In a ship's plot with the ship gone there is no distance, and the list is in no set
     * order. Empty where none are found, and in a level with none. Space weather does not hide it: the list is what the level knows.
     */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> getBlackHoles(HelmBlockEntity helm) {
        if (!(helm.getLevel() instanceof ServerLevel level)) {
            return List.of();
        }
        Vec3 here = helm.worldSpot();
        List<BlackHoles.Hole> holes = new ArrayList<>(BlackHoles.foundHoles(level));
        if (here != null) {
            holes.sort(Comparator.comparingDouble(hole -> hole.centre().distanceToSqr(here)));
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (BlackHoles.Hole hole : holes) {
            Vec3 centre = hole.centre();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("x", centre.x);
            row.put("y", centre.y);
            row.put("z", centre.z);
            row.put("kind", hole.kindId().toString());
            row.put("edge", hole.edge());
            row.put("reach", hole.reach());
            if (here != null) {
                row.put("distance", centre.distanceTo(here));
            }
            out.add(row);
        }
        return out;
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

    /**
     * The script's autopilot command: {@code command} (its function's name) and {@code x}, {@code y}, {@code z} for
     * {@code faceDirection} (a unit vector) and {@code holdPosition} (the spot); nil with none.
     */
    @Nullable
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getAutopilot(HelmBlockEntity helm) {
        HelmBlockEntity.Script script = helm.script();
        if (script == null || script.autopilot() == null) {
            return null;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("command", script.autopilot().name());
        out.put("serial", helm.commandSerial());
        if (script.autopilot() instanceof com.voidreclaimer.ship.Autopilot.FaceDirection way) {
            out.put("x", way.x());
            out.put("y", way.y());
            out.put("z", way.z());
        } else if (script.autopilot() instanceof com.voidreclaimer.ship.Autopilot.HoldPosition spot) {
            out.put("x", spot.x());
            out.put("y", spot.y());
            out.put("z", spot.z());
        } else if (script.autopilot() instanceof com.voidreclaimer.ship.Autopilot.MatchVelocity) {
            // The vessel it keeps pace with, its own and not the Helm's match (n1116z-ap-match-owns-target), named as getMatchedVessel names one
            // ("" for one with no name); none while it is out of range.
            var vessel = helm.commandVessel();
            if (vessel != null) {
                out.put("vessel", vessel.getName() == null ? "" : vessel.getName());
            }
        } else if (script.autopilot() instanceof com.voidreclaimer.ship.Autopilot.ApproachDock && helm.dockPhase() != null) {
            out.put("phase", helm.dockPhase());
        }
        Boolean reached = helm.faceReached();
        if (reached != null) {
            // The nose is on the way a facing command wants it (n1116z-ap-face-reached); left out until the Helm has ticked since the command.
            out.put("reached", reached);
        }
        return out;
    }

    /**
     * How the last autopilot command ended, or nil when none has since the Helm was loaded: {@code { serial, command, reason, byScript }}, the
     * number {@link #getAutopilot} gave the command, its name, how it ended ({@code vr_autopilot_done}'s reasons) and whether the Helm's own
     * script caused it (n1116z-ap-last-end, -self-flag). It is there after the command has gone, when {@code getAutopilot} is nil, and it
     * is not saved.
     */
    @Nullable
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getLastAutopilotEnd(HelmBlockEntity helm) {
        com.voidreclaimer.ship.CommandLog.End end = helm.lastEnd();
        if (end == null) {
            return null;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("serial", end.serial());
        out.put("command", end.command());
        out.put("reason", end.reason());
        out.put("byScript", end.own());
        return out;
    }

    /** Lets go of the Helm: true if the calling computer was its script. The Helm is then empty (or parked, with its parking hold on). */
    @LuaFunction(mainThread = true)
    public final boolean clearInput(HelmBlockEntity helm, IComputerAccess computer) {
        return helm.clearScript(new AttachedComputer(computer));
    }

    /** What the Helm's script last set: {@code surge}, {@code sway}, {@code heave}, {@code roll}, {@code pitch}, {@code yaw}, {@code dampener} and {@code rcsLock}; nil with no script. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getInput(HelmBlockEntity helm) {
        HelmBlockEntity.Script script = helm.script();
        if (script == null) {
            return null;
        }
        PilotAxes axes = script.axes();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("surge", axes.surge());
        out.put("sway", axes.sway());
        out.put("heave", axes.heave());
        out.put("roll", axes.roll());
        out.put("pitch", axes.pitch());
        out.put("yaw", axes.yaw());
        out.put("dampener", script.dampener());
        out.put("rcsLock", script.rcsLock());
        return out;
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
     * The dead man's switch, in seconds: a script that sets nothing ({@code setInput}, {@code setDampener}, {@code setRcsLock}, or an
     * autopilot command given or ended) for this long has lost the Helm, as one whose computer went ({@link #setOnScriptLoss}). 0 with the switch off (the server's
     * {@code helmScriptTimeout}).
     */
    @LuaFunction(mainThread = true)
    public final double getScriptTimeout(HelmBlockEntity helm) {
        return com.voidreclaimer.Config.HELM_SCRIPT_TIMEOUT.get() / 20.0;
    }

    /** {@code "hold"} or {@code "coast"}: {@link #setOnScriptLoss}. */
    @LuaFunction(mainThread = true)
    public final String getOnScriptLoss(HelmBlockEntity helm) {
        return helm.coastsOnScriptLoss() ? "coast" : "hold";
    }

    /** Whether the Helm holds its vessel because its script was lost. */
    @LuaFunction(mainThread = true)
    public final boolean isHoldingAfterScriptLoss(HelmBlockEntity helm) {
        return helm.holdsAfterScriptLoss();
    }

    /** Whether the Helm is built into a ship. */
    @LuaFunction(mainThread = true)
    public final boolean isOnShip(HelmBlockEntity helm) {
        return helm.readout().onShip();
    }

    /** Whether the parking hold is on: the Helm holds its vessel still while nobody sits in it. */
    @LuaFunction(mainThread = true)
    public final boolean isParked(HelmBlockEntity helm) {
        return helm.parked();
    }

    /**
     * Turns the parking hold on or off. Off, it also ends the hold a lost script left ({@link #isHoldingAfterScriptLoss}), so a script that
     * starts again can let the vessel coast without taking the Helm to do it (n1116z-ap-clear-loss-hold).
     */
    @LuaFunction(mainThread = true)
    public final void setParked(HelmBlockEntity helm, boolean parked) {
        helm.setParked(parked);
        if (!parked) {
            helm.endLossHold();
        }
    }

    /** The name of the vessel the Helm matches speed with ("" for one with no name), or nil with no match. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final String getMatchedVessel(HelmBlockEntity helm) {
        var vessel = helm.matchedVessel();
        return vessel == null ? null : vessel.getName() == null ? "" : vessel.getName();
    }

    /** Matches speed with the nearest other vessel in range: true when there was one. */
    @LuaFunction(mainThread = true)
    public final boolean matchNearestVessel(HelmBlockEntity helm) {
        return helm.getLevel() instanceof net.minecraft.server.level.ServerLevel server
                && com.voidreclaimer.ship.Ships.shipAt(server, helm.getBlockPos()) instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel ship
                && helm.matchNearest(server, ship) != null;
    }

    /** Ends the speed match: the dampener stops the vessel dead again. */
    @LuaFunction(mainThread = true)
    public final void clearMatchedVessel(HelmBlockEntity helm) {
        helm.clearMatch();
    }

    /** The name of whoever flies the vessel, from the Helm or a Crew Station, or nil. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final String getPilot(HelmBlockEntity helm) {
        return helm.pilot() == null ? null : helm.pilot().getGameProfile().getName();
    }

    /** Everyone in the vessel's chairs, the Helm's sitter first: a list of {name, seat = "helm" or "station", flies}. */
    @LuaFunction(mainThread = true)
    public final java.util.List<Map<String, Object>> getCrew(HelmBlockEntity helm) {
        return helm.controls().crew().stream().map(member -> {
            Map<String, Object> out = new LinkedHashMap<String, Object>();
            out.put("name", member.name());
            out.put("seat", member.station() ? "station" : "helm");
            out.put("flies", member.flies());
            return out;
        }).toList();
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

    /** Thrusters the Helm found on its ship. */
    @LuaFunction(mainThread = true)
    public final int getThrusterCount(HelmBlockEntity helm) {
        return helm.readout().thrusters();
    }

    /** How well the ship can push each way, 0 to 1: forward, back, right, left, up, down. */
    @LuaFunction(mainThread = true)
    public final Map<String, Double> getTranslation(HelmBlockEntity helm) {
        return named(MOVES, helm.readout().move());
    }

    /** How well the ship can turn each way, 0 to 1: rollRight, rollLeft, noseUp, noseDown, yawLeft, yawRight. */
    @LuaFunction(mainThread = true)
    public final Map<String, Double> getRotation(HelmBlockEntity helm) {
        return named(TURNS, helm.readout().turn());
    }

    /** Fuel and energy across the ship's thrusters: {fuel, fuelCapacity, energy, energyCapacity}. */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getSupplies(HelmBlockEntity helm) {
        HelmBlockEntity.Readout r = helm.readout();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("fuel", r.fuel());
        out.put("fuelCapacity", r.fuelCapacity());
        out.put("energy", r.energy());
        out.put("energyCapacity", r.energyCapacity());
        return out;
    }

    /** Forge Energy the Helm holds to charge its pilot's body with; flying uses none of it. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(HelmBlockEntity helm) {
        return helm.power().getEnergyStored();
    }

    /** The most Forge Energy the Helm holds. */
    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(HelmBlockEntity helm) {
        return helm.power().getMaxEnergyStored();
    }

    /** The energy a second the Helm gave its pilot's body at its last look, about a second ago; 0 while it charges no one. */
    @LuaFunction(mainThread = true)
    public final double getPilotCharge(HelmBlockEntity helm) {
        return helm.power().charge();
    }

    /** The ship's speed along the Helm's axes, blocks per second: {@code surge} forward, {@code sway} right, {@code heave} up. */
    @LuaFunction(mainThread = true)
    public final Map<String, Double> getVelocity(HelmBlockEntity helm) {
        HelmBlockEntity.Readout r = helm.readout();
        Map<String, Double> out = named(new String[] {"surge", "sway", "heave"}, r.velocity());
        out.put("speed", r.speed());
        return out;
    }

    /**
     * The Helm's top speed in blocks per second (the config {@code ship.helmSpeedCap}): the keys, a script's axes and the Helm's holds stop
     * adding speed there, as the pilot's HUD shows. 0 on no ship (the Helm has no readout then), so a script need not hard-code the number
     * (n1116z-ap-speed-cap).
     */
    @LuaFunction(mainThread = true)
    public final double getSpeedCap(HelmBlockEntity helm) {
        return helm.readout().speedCap();
    }

    /**
     * The most the thrusters can speed the vessel up in any one way, in blocks per second squared: their strongest push over the vessel's
     * mass, as the pilot's black hole row reads it, worked out when asked so an idle Helm tells it too. 0 on no ship, or when the mass is not known (n1116z-ap-acceleration). A script can tell from it
     * how long a burn takes, or whether the ship can still climb out of a black hole's pull.
     */
    @LuaFunction(mainThread = true)
    public final double getAcceleration(HelmBlockEntity helm) {
        return helm.acceleration();
    }

    /**
     * The G-force the vessel's blocks feel, in g (n1118c-helm-getg): {@code reading} is what its furthest block is pulled this tick,
     * {@code load} the reading as it builds up and cools down (the number that wears the blocks, and the pilot's meter) and {@code limit}
     * the load they can hold before they wear (the config {@code blockWear.gLimit}), so a script can ease off before they do. A black
     * hole's pull on every block alike is not felt, as in the debug command. All 0 on no ship, or before the vessel has been read (a tick
     * or two after it loads), and {@code limit} is 0 when G-force wear is off.
     */
    @LuaFunction(mainThread = true)
    public final Map<String, Double> getG(HelmBlockEntity helm) {
        ShipG.Reading read = null;
        if (helm.getLevel() instanceof ServerLevel server) {
            java.util.UUID ship = Ships.idAt(server, helm.getBlockPos());
            read = ship == null ? null : ShipG.of(server, ship);
        }
        return g(read == null ? 0.0 : read.reading(), read == null ? 0.0 : read.load(),
                com.voidreclaimer.Config.BLOCK_WEAR_ENABLED.get() ? com.voidreclaimer.Config.BLOCK_WEAR_G_LIMIT.get() : 0.0);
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

    /** What {@link #getG} gives for a reading, a load and a limit, all in g. */
    static Map<String, Double> g(double reading, double load, double limit) {
        return named(new String[] {"reading", "load", "limit"}, new double[] {reading, load, limit});
    }

    /** The ship's turning rate, degrees per second, as the pilot reads it: roll right, nose up, yaw right. */
    @LuaFunction(mainThread = true)
    public final Map<String, Double> getSpin(HelmBlockEntity helm) {
        return named(new String[] {"rollRight", "noseUp", "yawRight"}, helm.readout().spin());
    }

    /** The vessel's name, or nil when it has none. While docked it is still the vessel's, not the station's. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final String getVesselName(HelmBlockEntity helm) {
        String name = helm.readout().vessel();
        return name.isEmpty() ? null : name;
    }

    /** The vessel's registry number, such as "VR-0412", or nil on a station and on no vessel. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final String getRegistryNumber(HelmBlockEntity helm) {
        var entry = helm.vesselEntry();
        return entry == null ? null : entry.registry();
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

    /** The vessel's log, or nil when it has none: how far it has moved in blocks, its jumps and crashes, and the world's day it was built on. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final java.util.Map<String, Object> getLogbook(HelmBlockEntity helm) {
        var entry = helm.vesselEntry();
        return entry == null ? null : java.util.Map.of("distance", entry.distance(), "jumps", entry.jumps(), "crashes", entry.crashes(),
                "builtDay", entry.builtDay());
    }

    /** Whether the vessel's transponder is on, so that others' contacts show its name, or nil when it is on no vessel. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final Boolean isTransponderOn(HelmBlockEntity helm) {
        var entry = helm.vesselEntry();
        return entry == null ? null : !entry.quiet();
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

    /** Whether a station's Docking Clamp holds the vessel. */
    @LuaFunction(mainThread = true)
    public final boolean isDocked(HelmBlockEntity helm) {
        return helm.readout().docked();
    }

    /** The name of the station holding the vessel, or nil when it is not docked or the station has no name. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final String getDockedTo(HelmBlockEntity helm) {
        String name = helm.readout().dockedTo();
        return name.isEmpty() ? null : name;
    }

    /** Which way the ship points, degrees: nose above the horizon, roll to the right, compass heading of the nose. */
    @LuaFunction(mainThread = true)
    public final Map<String, Double> getAttitude(HelmBlockEntity helm) {
        var a = helm.readout().attitude();
        return named(new String[] {"pitch", "roll", "heading"}, new double[] {a.pitch(), a.roll(), a.heading()});
    }

    /**
     * The way in to the nearest free Docking Clamp on another ship within config {@code ship.dockingRange} blocks of the hull (64 by
     * default), or nil when there is none or the vessel is docked: {@code station} (its name, absent when it has none), {@code distance} (blocks from the hull to the cell in front of the
     * clamp), {@code closing} (blocks a second toward it, negative when backing off), {@code drift} (the speed against the station along
     * the Helm's forward, right and up), {@code yaw} and {@code level} (degrees off a quarter turn and off level against the station),
     * {@code tolerance} (how far off each may be), {@code powered}, {@code faceClear}, {@code ready} (the clamp would take the vessel on
     * touching), {@code point} (the cell's middle in the world: x, y, z) and, for two seconds after the clamp turned the vessel away,
     * {@code refused} ("misaligned", or "blocked" when its landing cells were taken).
     */
    @Nullable
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getApproach(HelmBlockEntity helm) {
        DockingApproach a = helm.readout().approach();
        if (a == null) {
            return null;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        if (!a.station().isEmpty()) {
            out.put("station", a.station());
        }
        out.put("distance", a.distance());
        out.put("closing", a.closing());
        out.put("drift", named(new String[] {"forward", "right", "up"}, a.drift()));
        out.put("yaw", a.yaw());
        out.put("level", a.level());
        out.put("tolerance", a.tolerance());
        out.put("powered", a.powered());
        out.put("faceClear", a.faceClear());
        out.put("ready", a.ready());
        out.put("point", Map.of("x", a.point().x, "y", a.point().y, "z", a.point().z));
        if (a.refused() != DockingClampBlockEntity.Status.IDLE) {
            out.put("refused", a.refused().name().toLowerCase(Locale.ROOT));
        }
        return out;
    }

    /**
     * The condition of the vessel the Helm is built into (block wear PR 8a): how many of its blocks that wear are {@code whole},
     * {@code worn}, {@code damaged} and {@code failing}, how many {@code ghosts} it has (blocks broken off it that the Nanite Swarm or a
     * repair drone can put back), and {@code missing}, those ghosts by block id. Read from its loaded blocks, at most once a second.
     * Nil for a Helm on no vessel.
     */
    @Nullable
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getWear(HelmBlockEntity helm) {
        if (!(helm.getLevel() instanceof ServerLevel level)) {
            return null;
        }
        ServerSubLevel ship = Ships.shipAt(level, helm.getBlockPos());
        if (ship == null) {
            return null;
        }
        WearCensus.Count count = WearCensus.of(level, ship, WearCensus.READOUT_TICKS).count();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("whole", count.whole());
        out.put("worn", count.worn());
        out.put("damaged", count.damaged());
        out.put("failing", count.failing());
        out.put("ghosts", count.ghosts());
        Map<String, Object> missing = new LinkedHashMap<>();
        count.missing().forEach((id, n) -> missing.put(id.toString(), n));
        out.put("missing", missing);
        return out;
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

    private static Map<String, Double> named(String[] names, double[] values) {
        Map<String, Double> out = new LinkedHashMap<>();
        for (int i = 0; i < names.length; i++) {
            out.put(names[i], values[i]);
        }
        return out;
    }
}
