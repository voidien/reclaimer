package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.jump.JumpDriveBlockEntity;
import com.voidreclaimer.ship.jump.JumpList;
import com.voidreclaimer.ship.jump.JumpRefusal;
import com.voidreclaimer.ship.jump.Jumps;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Lua functions of the Jump Drive (CC: Tweaked generic peripheral; jump drive PR 3): its own charge, and what the drives aboard its vessel
 * hold together for a jump, to watch a long charge fill; and the jump (PR 4b): the places the drive's owner knows (the player who placed
 * it, while online), whether a jump there could start and why not, the start itself and a cancel. Events: {@code vr_jump_spooling},
 * {@code vr_jump_stopped}, {@code vr_jumped} ({@link CCEventBridge}).
 */
public final class JumpDrivePeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("jump_drive").toString();
    }

    /**
     * Starts this computer's jump events from the drive: {@code vr_jump_spooling}, {@code vr_jump_stopped} and {@code vr_jumped}, for its
     * vessel's jumps. They come while the drive's chunk is loaded and the server runs; true when it was not listening already.
     */
    @LuaFunction
    public final boolean listen(JumpDriveBlockEntity drive, IComputerAccess computer) {
        return ListeningComputers.listen(drive, computer);
    }

    /** Ends {@link #listen} for the calling computer; false if it was not listening. */
    @LuaFunction
    public final boolean stopListening(JumpDriveBlockEntity drive, IComputerAccess computer) {
        return ListeningComputers.stop(drive, computer);
    }

    /** Forge Energy this drive holds. */
    @LuaFunction(mainThread = true)
    public final long getEnergy(JumpDriveBlockEntity drive) {
        return drive.stored();
    }

    /** The most this drive holds. */
    @LuaFunction(mainThread = true)
    public final long getEnergyCapacity(JumpDriveBlockEntity drive) {
        return drive.capacity();
    }

    /** The most Forge Energy this drive takes in a tick. */
    @LuaFunction(mainThread = true)
    public final long getChargeRate(JumpDriveBlockEntity drive) {
        return drive.chargeRate();
    }

    /** Forge Energy the drives aboard this vessel hold together: what a jump can spend. Off a vessel, this drive's own. */
    @LuaFunction(mainThread = true)
    public final long getVesselEnergy(JumpDriveBlockEntity drive) {
        return drive.pool().stored();
    }

    /** The most the drives aboard this vessel hold together. */
    @LuaFunction(mainThread = true)
    public final long getVesselCapacity(JumpDriveBlockEntity drive) {
        return drive.pool().capacity();
    }

    /** How many drives are aboard this vessel and pool their charge, this one included. */
    @LuaFunction(mainThread = true)
    public final int getDrives(JumpDriveBlockEntity drive) {
        return drive.pool().drives();
    }

    /**
     * The places this drive's owner knows, marks first then known places, each a table: {@code name}, {@code kind} ({@code "mark"} or a
     * known place's kind, such as {@code "void_reclaimer:relay"}), {@code dimension}, {@code x}, {@code y}, {@code z}, and, aboard a vessel,
     * {@code distance}, {@code cost} (for the mass of the vessel and every hull joined to it) and {@code reason} (nil when a jump there could start now, else why not, as {@link #canJump} says).
     * Empty for a drive with no owner, or one whose owner is away.
     */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> getPlaces(JumpDriveBlockEntity drive) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (!(drive.getLevel() instanceof ServerLevel level)) {
            return out;
        }
        List<JumpList.Place> places = Jumps.placesOf(level.getServer(), drive);
        if (places.isEmpty()) {
            return out;
        }
        Jumps.Look look = Jumps.lookFrom(level, drive);
        for (JumpList.Place place : places) {
            out.add(describe(look, place.name(), place.kind(), place.dimension(), place.at()));
        }
        return out;
    }

    /**
     * Whether this drive's vessel could start a jump to the owner's place {@code name} now: {@code true}, or {@code false} and why, such as
     * {@code "not_charged"}, {@code "too_far"} or {@code "unknown_place"} (the reasons are listed in {@code docs/CC_PERIPHERALS.md}).
     * {@code options} as {@link #jump} reads them.
     */
    @LuaFunction(mainThread = true)
    public final MethodResult canJump(JumpDriveBlockEntity drive, String name, Optional<Map<?, ?>> options) throws LuaException {
        Jumps.Say say = say(options);
        if (!(drive.getLevel() instanceof ServerLevel level)) {
            return MethodResult.of(false, JumpRefusal.NO_VESSEL.key());
        }
        Optional<JumpList.Place> target = JumpList.named(Jumps.placesOf(level.getServer(), drive), name);
        JumpRefusal refusal = target.isEmpty() ? JumpRefusal.UNKNOWN_PLACE : Jumps.lookFrom(level, drive).refusal(target.get().dimension(), target.get().at(), say);
        return answer(refusal);
    }

    /**
     * Starts this drive's vessel spooling for a jump to the owner's place {@code name}: {@code true}, or {@code false} and why. It jumps
     * once the spool is done, and {@code vr_jumped} or {@code vr_jump_stopped} says how it went. A jump that would take a station along is
     * refused ({@code "station"}) unless {@code options.station} is true, and one of a vessel tied to something fixed ({@code "tied"}) unless
     * {@code options.force} is, which breaks the joint as the vessel jumps.
     */
    @LuaFunction(mainThread = true)
    public final MethodResult jump(JumpDriveBlockEntity drive, String name, Optional<Map<?, ?>> options) throws LuaException {
        Jumps.Say say = say(options);
        if (!(drive.getLevel() instanceof ServerLevel level)) {
            return MethodResult.of(false, JumpRefusal.NO_VESSEL.key());
        }
        return answer(Jumps.startByComputer(level, drive, name, say));
    }

    /** Stops this drive's vessel's spool, if it has one; nothing was paid. Whether there was one. */
    @LuaFunction(mainThread = true)
    public final boolean cancel(JumpDriveBlockEntity drive) {
        if (!(drive.getLevel() instanceof ServerLevel level)) {
            return false;
        }
        Jumps.Spool spool = Jumps.spoolOf(level, drive);
        return spool != null && Jumps.cancel(level.getServer(), spool.ship());
    }

    /** This drive's vessel's spool, or nil: {@code place} and {@code ticksLeft} (0 once it only waits for the far end). */
    @LuaFunction(mainThread = true)
    @Nullable
    public final Map<String, Object> getSpool(JumpDriveBlockEntity drive) {
        if (!(drive.getLevel() instanceof ServerLevel level)) {
            return null;
        }
        Jumps.Spool spool = Jumps.spoolOf(level, drive);
        if (spool == null) {
            return null;
        }
        Map<String, Object> table = new LinkedHashMap<>();
        table.put("place", spool.place());
        table.put("ticksLeft", spool.ticksLeft(level.getGameTime()));
        return table;
    }

    /** What {@code options} lets a jump do: {@code station} and {@code force}, each false when it is missing; anything but a boolean is an error. */
    private static Jumps.Say say(Optional<Map<?, ?>> options) throws LuaException {
        return options.isEmpty() ? Jumps.Say.NOTHING : new Jumps.Say(yes(options.get(), "station"), yes(options.get(), "force"));
    }

    private static boolean yes(Map<?, ?> options, String key) throws LuaException {
        Object value = options.get(key);
        if (value != null && !(value instanceof Boolean)) {
            throw new LuaException("bad option " + key + " (a boolean expected)");
        }
        return Boolean.TRUE.equals(value);
    }

    private static MethodResult answer(@Nullable JumpRefusal refusal) {
        return refusal == null ? MethodResult.of(true) : MethodResult.of(false, refusal.key());
    }

    private static Map<String, Object> describe(Jumps.Look look, String name, String kind, ResourceKey<Level> dimension, Vec3 at) {
        Map<String, Object> table = new LinkedHashMap<>();
        table.put("name", name);
        table.put("kind", kind);
        table.put("dimension", dimension.location().toString());
        table.put("x", at.x);
        table.put("y", at.y);
        table.put("z", at.z);
        if (look.aboard()) {
            table.put("distance", look.distance(at));
            table.put("cost", look.cost(at));
            JumpRefusal refusal = look.refusal(dimension, at);
            if (refusal != null) {
                table.put("reason", refusal.key());
            }
        }
        return table;
    }
}
