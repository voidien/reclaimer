package com.voidreclaimer.compat.cc;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.helper.RepairWork;
import com.voidreclaimer.station.BayCopies;
import com.voidreclaimer.station.BayShape;
import com.voidreclaimer.station.RepairBayBlockEntity;
import com.voidreclaimer.station.RepairBays;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Lua functions of the Repair Bay (CC: Tweaked generic peripheral): its state, its work, letting go and taking hold, and its event. */
public final class RepairBayPeripheral implements GenericPeripheral {
    /** What {@link #start} answers while the vessel inside is flown: it stays let go, for the hold would let it go again at once. */
    public static final String PILOT_THRUSTING = "pilot_thrusting";
    /** What {@link #start} answers while the vessel inside moves faster than the bay takes one: it stays let go until it slows. */
    public static final String TOO_FAST = "too_fast";

    @Override
    public String id() {
        return VoidReclaimer.id("repair_bay").toString();
    }

    /**
     * Asks for this bay's events on the calling computer: {@code vr_repair_short}, with the vessel's name and what the bay lacks, and
     * {@code vr_repair_done}, with the vessel's name and the blocks put back and mended ({@link CCEventBridge}). False if it was listening already. Not kept over a restart of the computer or the server.
     */
    @LuaFunction
    public final boolean listen(RepairBayBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.listen(block, computer);
    }

    /** Ends {@link #listen} for the calling computer; false if it was not listening. */
    @LuaFunction
    public final boolean stopListening(RepairBayBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.stop(block, computer);
    }

    /**
     * Whether the bay is formed and why not: {@code formed} (boolean); {@code status}: formed, open (a gap in the frame, or no box round
     * the bay), too_small, too_big, unloaded (part of the frame is not loaded: the bay keeps what it was) or on_ship (built aboard a
     * vessel), and once formed holding (the one vessel wholly inside, held still), crowded (two or more inside: none held) or let_go (the
     * one inside was let go, until it leaves); while holding, working (repairing it), short (work is left the bay can't pay for) and done
     * (repaired and let go, until it leaves); {@code minSide} and {@code maxSide}; with a box, {@code size} {x, y, z} and its corners
     * {@code min} and {@code max}; with a gap or a cell not loaded, {@code at} {x, y, z}; holding, {@code vessel}, its name ("" for an
     * unnamed one), and {@code copy} {blocks, savedAt, owed} when the bay keeps a copy of it (bay-copy); short, {@code lack}:
     * {@code {dust = kind}}, {@code {item = id}} or {@code {energy = FE a block}}.
     */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getStatus(RepairBayBlockEntity bay) {
        Map<String, Object> out = new HashMap<>();
        out.put("formed", bay.isFormed());
        out.put("status", status(bay));
        out.put("minSide", BayShape.MIN_SIDE);
        out.put("maxSide", RepairBays.maxSide());
        BayShape.Box box = bay.box();
        if (box != null) {
            out.put("size", Map.of("x", box.sizeX(), "y", box.sizeY(), "z", box.sizeZ()));
            out.put("min", xyz(box.min()));
            out.put("max", xyz(box.max()));
        }
        if (bay.at() != null) {
            out.put("at", xyz(bay.at()));
        }
        if (bay.held() != null) {
            out.put("vessel", bay.heldName());
            if (bay.getLevel() instanceof ServerLevel level) {
                BayCopies.of(level, bay.held()).ifPresent(copy -> out.put("copy", Map.of("blocks", copy.size(), "savedAt", copy.savedAt(), "owed", copy.owed())));
            }
        }
        putLack(bay, out);
        return out;
    }

    /**
     * The bay's work on the vessel it holds: {@code fe} (Forge Energy stored), {@code feMax} (the most it stores), {@code fePerBlock} (what
     * one block's work costs, for its size) and {@code blocksPerSecond} (its pace), always; holding, {@code vessel} (its name), what is left
     * (its worn blocks looked through at most a second ago), {@code ghosts} (to put back) and {@code cracks} (worn blocks to mend), what was
     * done since it was held, {@code putBack} and {@code mended} (stages: a failing block is three), and {@code eta}, the seconds the rest
     * takes at its pace once paid for; short, {@code lack}, as {@link #getStatus}.
     */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getWork(RepairBayBlockEntity bay) {
        Map<String, Object> out = new HashMap<>();
        int pace = Config.REPAIR_BAY_BLOCKS_PER_SECOND.get();
        out.put("fe", bay.energy().stored());
        out.put("feMax", bay.energy().getMaxEnergyStored());
        out.put("fePerBlock", bay.fePerBlock());
        out.put("blocksPerSecond", pace);
        RepairWork.Count left = bay.leftNow();
        if (left != null) {
            out.put("vessel", bay.heldName());
            out.put("ghosts", left.ghosts());
            out.put("cracks", left.cracks());
            out.put("putBack", bay.filled());
            out.put("mended", bay.mended());
            out.put("eta", (left.steps() + pace - 1) / pace);
        }
        putLack(bay, out);
        return out;
    }

    /**
     * Everything the rest of the work on the held vessel wants against what is to hand now, or nil when the bay holds none: {@code vessel},
     * {@code items} by item id and {@code dust} by kind, each {@code {need, have, short}}, {@code energy} {@code {need, have, short}} in FE,
     * the counts {@code ghosts}, {@code unloaded}, {@code notFromItems}, {@code cracks}, {@code stages} and {@code steps}, and
     * {@code enough} ({@link BayNeeds#of}). {@code getStatus}'s {@code lack} names only the first thing short; this is the whole bill.
     */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getNeeds(RepairBayBlockEntity bay) {
        RepairWork.Bill bill = bay.bill();
        return bill == null ? null : BayNeeds.of(bay.heldName(), bill, bay.fePerBlock(), bay.energy().stored());
    }

    /**
     * Takes hold of the one vessel wholly inside the box again, after it was let go ({@link #stop}, its flyer's thrust or done) and before
     * it left; returns the status, as {@link #getStatus} has it, or {@code pilot_thrusting} while its pilot (or a Helm script) thrusts,
     * when it stays let go, or {@code too_fast} while it moves faster than {@code repairBay.captureSpeed}, when it stays let go too.
     */
    @LuaFunction(mainThread = true)
    public final String start(RepairBayBlockEntity bay) {
        if (bay.tooFastToStart()) {
            return TOO_FAST;
        }
        return bay.start() ? status(bay) : PILOT_THRUSTING;
    }

    /** Lets the held vessel go; it is not held again until it has left the box, or {@link #start}. Returns the status. */
    @LuaFunction(mainThread = true)
    public final String stop(RepairBayBlockEntity bay) {
        bay.stop();
        return status(bay);
    }

    private static String status(RepairBayBlockEntity bay) {
        return bay.status().name().toLowerCase(Locale.ROOT);
    }

    private static void putLack(RepairBayBlockEntity bay, Map<String, Object> out) {
        if (bay.status() == RepairBayBlockEntity.Status.SHORT) {
            if (bay.energyShort() > 0) {
                out.put("lack", Map.of("energy", bay.energyShort()));
            } else {
                bay.lack().ifPresent(lack -> out.put("lack", Map.of(lack.dust() ? "dust" : "item", lack.id().toString())));
            }
        }
    }

    private static Map<String, Object> xyz(BlockPos pos) {
        return Map.of("x", pos.getX(), "y", pos.getY(), "z", pos.getZ());
    }
}
