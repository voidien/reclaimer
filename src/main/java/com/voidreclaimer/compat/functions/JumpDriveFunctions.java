package com.voidreclaimer.compat.functions;

import com.voidreclaimer.ship.jump.JumpDriveBlockEntity;
import com.voidreclaimer.ship.jump.JumpList;
import com.voidreclaimer.ship.jump.JumpRefusal;
import com.voidreclaimer.ship.jump.Jumps;
import dan200.computercraft.api.lua.LuaFunction;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Lua functions of the Jump Drive (jump drive PR 3): its own charge, and what the drives aboard its vessel
 * hold together for a jump, to watch a long charge fill; and the jump (PR 4b): the places the drive's owner knows (the player who placed
 * it, while online), whether a jump there could start and why not, the start itself and a cancel. Events: {@code vr_jump_spooling},
 * {@code vr_jump_stopped}, {@code vr_jumped} ({@code CCEventBridge}).
 */
public class JumpDriveFunctions {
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
     * {@code distance}, {@code cost} (for the mass of the vessel and every hull joined to it) and {@code reason} (nil when a jump there could start now, else why not, as {@code canJump} says).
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
