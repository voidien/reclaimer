package com.voidreclaimer.compat.functions;

import com.voidreclaimer.Config;
import com.voidreclaimer.fabricator.Fabricator;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorJob;
import com.voidreclaimer.fabricator.StockOrders;
import com.voidreclaimer.fabricator.StorageCrafting;
import com.voidreclaimer.fabricator.StorageLinks;
import dan200.computercraft.api.lua.LuaFunction;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lua functions of the Fabricator. A job is paid from a body, so only a player queues one; a computer
 * reads the queue and the output, can cancel a job, whose items go into the output, and can ask to be told when a job finishes
 * ({@code listen}). What it makes leaves through pipes and funnels. A computer queues a job too ({@code craft}), paid from the storage
 * touching the Fabricator, with no body: so its dust comes from the dust sources touching the Fabricator or aboard its ship, and no body
 * energy; it uses the milestones and learned recipes of the player who placed the Fabricator, while they are in the game
 * ({@link com.voidreclaimer.fabricator.StorageCrafting}).
 * It can also give the Fabricator standing orders, which keep a stock in that storage ({@code setStock}, {@link com.voidreclaimer.fabricator.StockOrders}).
 */
public class FabricatorFunctions {
    /** Where a job's items are paid from: {@code both} (the storage first, then a body: the default), {@code storage} or {@code body}. */
    @LuaFunction(mainThread = true)
    public final String getPayMode(FabricatorBlockEntity fabricator) {
        return fabricator.pay().getSerializedName();
    }

    /** Where what a job makes goes: {@code slots} (the output slots: the default) or {@code storage} (into the storage, the slots when it is full). */
    @LuaFunction(mainThread = true)
    public final String getOutputMode(FabricatorBlockEntity fabricator) {
        return fabricator.outputTo().getSerializedName();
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

    /** What the storage touching it holds, that a job could use: one {@code {name, count}} for each item, as the screen counts it. */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> getStorage(FabricatorBlockEntity fabricator) {
        List<Map<String, Object>> held = new ArrayList<>();
        if (fabricator.getLevel() != null) {
            for (net.minecraft.world.item.ItemStack stack : StorageLinks.forScreen(fabricator.getLevel(), fabricator.getBlockPos())) {
                held.add(LuaValues.item(stack));
            }
        }
        return held;
    }

    /** Lets go of the standing orders it can't read, for good: how many it was. They are kept as saved until a script says so. */
    @LuaFunction(mainThread = true)
    public final int clearUnreadStock(FabricatorBlockEntity fabricator) {
        return fabricator.clearUnreadOrders();
    }

    /** Lets go of the saved patterns it can't read, for good: how many it was. They are kept as saved until a script says so. */
    @LuaFunction(mainThread = true)
    public final int clearUnreadSavedPatterns(FabricatorBlockEntity fabricator) {
        return fabricator.clearUnreadSavedPatterns();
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
}
