package com.voidreclaimer.compat.cc;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorJob;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lua functions of the Fabricator (CC: Tweaked generic peripheral). A job is paid from a body, so only a player queues one; a computer
 * reads the queue and the output, can cancel a job, whose items go into the output, and can ask to be told when a job finishes
 * ({@link #listen}). What it makes leaves through pipes and funnels.
 * Queuing from Lua waits for storage links (step 3), which give a computer something to pay from.
 */
public final class FabricatorPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("fabricator").toString();
    }

    /**
     * Asks for this Fabricator's events on the calling computer: {@code vr_fabricator_done} when a job finishes ({@link CCEventBridge}).
     * False if it was listening already. Not kept over a restart of the computer or the server.
     */
    @LuaFunction
    public final boolean listen(FabricatorBlockEntity fabricator, IComputerAccess computer) {
        return fabricator.getLevel() != null && ListeningComputers.listen(fabricator.getLevel(), fabricator.getBlockPos(), computer);
    }

    /** Ends {@link #listen} for the calling computer; false if it was not listening. */
    @LuaFunction
    public final boolean stopListening(FabricatorBlockEntity fabricator, IComputerAccess computer) {
        return fabricator.getLevel() != null && ListeningComputers.stop(fabricator.getLevel(), fabricator.getBlockPos(), computer);
    }

    /** The queue, the job being worked first: one {recipe, name, count, progress} each, progress from 0 to 1. */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> getJobs(FabricatorBlockEntity fabricator) {
        List<Map<String, Object>> jobs = new ArrayList<>();
        for (FabricatorJob job : fabricator.jobs()) {
            Map<String, Object> entry = new LinkedHashMap<>(LuaValues.item(job.result()));
            entry.put("recipe", job.recipe().toString());
            entry.put("progress", (double) job.share());
            jobs.add(entry);
        }
        return jobs;
    }

    /** How many jobs its queue holds at most. */
    @LuaFunction(mainThread = true)
    public final int getQueueLimit(FabricatorBlockEntity fabricator) {
        return Config.FABRICATOR_QUEUE.get();
    }

    /** Its output slots: slot number to {name, count}. */
    @LuaFunction(mainThread = true)
    public final Map<Integer, Map<String, Object>> getOutput(FabricatorBlockEntity fabricator) {
        return LuaValues.items(fabricator.output());
    }

    /**
     * Cancels job {@code index} (from 1, as {@link #getJobs} lists them) and puts what it took into the output, as a computer has no body
     * to give it back to. Returns false, with nothing changed, when the items would not all fit, or when the job took dust: only a body holds
     * dust, so only its owner cancels that job.
     */
    @LuaFunction(mainThread = true)
    public final boolean cancel(FabricatorBlockEntity fabricator, int index) throws LuaException {
        if (index < 1 || index > fabricator.jobs().size()) {
            throw new LuaException("No job " + index + ": the queue holds " + fabricator.jobs().size());
        }
        return fabricator.cancelIntoOutput(index - 1);
    }

    /** The pattern laid out in its Grid: cell number (1 to 9, row by row) to {name, count}; empty cells left out. */
    @LuaFunction(mainThread = true)
    public final Map<Integer, Map<String, Object>> getPattern(FabricatorBlockEntity fabricator) {
        Map<Integer, Map<String, Object>> cells = new LinkedHashMap<>();
        List<net.minecraft.world.item.ItemStack> pattern = fabricator.pattern();
        for (int cell = 0; cell < pattern.size(); cell++) {
            if (!pattern.get(cell).isEmpty()) {
                cells.put(cell + 1, LuaValues.item(pattern.get(cell)));
            }
        }
        return cells;
    }

    /** The crafting recipe the pattern lays out, as an id, or nil. */
    @LuaFunction(mainThread = true)
    public final String getPatternRecipe(FabricatorBlockEntity fabricator) {
        var recipe = fabricator.patternRecipe();
        return recipe == null ? null : recipe.id().toString();
    }

    /** Forge Energy in its buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(FabricatorBlockEntity fabricator) {
        return fabricator.storedEnergy();
    }

    /** The size of its buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(FabricatorBlockEntity fabricator) {
        return fabricator.energyCapacity();
    }

    /** Whether its last tick of work ran on power, so faster. */
    @LuaFunction(mainThread = true)
    public final boolean isPowered(FabricatorBlockEntity fabricator) {
        return fabricator.powered();
    }

    /** Whether the job in front is done and waits for room in the output. */
    @LuaFunction(mainThread = true)
    public final boolean isWaitingForRoom(FabricatorBlockEntity fabricator) {
        return fabricator.waitingForRoom();
    }
}
