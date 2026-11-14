package com.voidreclaimer.compat.cc;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.Fabricator;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorJob;
import com.voidreclaimer.fabricator.FabricatorRules;
import com.voidreclaimer.fabricator.StorageCrafting;
import com.voidreclaimer.fabricator.StorageLinks;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/**
 * Lua functions of the Fabricator (CC: Tweaked generic peripheral). A job is paid from a body, so only a player queues one; a computer
 * reads the queue and the output, can cancel a job, whose items go into the output, and can ask to be told when a job finishes
 * ({@link #listen}). What it makes leaves through pipes and funnels. A computer queues a job too ({@link #craft}), paid from the storage
 * touching the Fabricator, with no body: so no dust, no milestone and no body energy ({@link com.voidreclaimer.fabricator.StorageCrafting}).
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
        return ListeningComputers.listen(fabricator, computer);
    }

    /** Ends {@link #listen} for the calling computer; false if it was not listening. */
    @LuaFunction
    public final boolean stopListening(FabricatorBlockEntity fabricator, IComputerAccess computer) {
        return ListeningComputers.stop(fabricator, computer);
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

    /** The id a script names a recipe by: {@code minecraft:stick}, or just {@code stick} for a vanilla one. */
    private static ResourceLocation recipeId(String recipe) throws LuaException {
        ResourceLocation id = ResourceLocation.tryParse(recipe);
        if (id == null) {
            throw new LuaException("Not a recipe id: " + recipe);
        }
        return id;
    }

    private static String reason(FabricatorRules.Result result) {
        return result.name().toLowerCase(Locale.ROOT);
    }

    /**
     * Queues {@code count} jobs (one when left out) of {@code recipe} (a crafting recipe's id, or one of the Fabricator's own), paid from
     * the storage touching it. A job costs no body energy, takes no dust and needs no milestone: a recipe that does is refused. Returns
     * how many it queued, and, when that is fewer than asked for, why it stopped: {@code not_a_recipe}, {@code locked} (a recipe behind a
     * milestone, or a world that limits crafting to known recipes), {@code queue_full}, {@code missing_dust}, {@code missing_items} or
     * {@code refused} (an addon stopped it).
     */
    @LuaFunction(mainThread = true)
    public final MethodResult craft(FabricatorBlockEntity fabricator, String recipe, Optional<Integer> count) throws LuaException {
        int wanted = count.orElse(1);
        if (wanted < 1) {
            throw new LuaException("The count must be at least 1");
        }
        ResourceLocation id = recipeId(recipe);
        if (!(fabricator.getLevel() instanceof ServerLevel level)) {
            return MethodResult.of(0, reason(FabricatorRules.Result.NOT_A_RECIPE));
        }
        int queued = 0;
        FabricatorRules.Result result = FabricatorRules.Result.QUEUED;
        while (queued < wanted && (result = StorageCrafting.craft(level, fabricator, id, true)) == FabricatorRules.Result.QUEUED) {
            queued++;
        }
        return queued >= wanted ? MethodResult.of(queued) : MethodResult.of(queued, reason(result));
    }

    /** True if {@link #craft} would queue {@code recipe} now (the same checks, nothing paid), else false and why, as {@link #craft} says. */
    @LuaFunction(mainThread = true)
    public final MethodResult canCraft(FabricatorBlockEntity fabricator, String recipe) throws LuaException {
        ResourceLocation id = recipeId(recipe);
        if (!(fabricator.getLevel() instanceof ServerLevel level)) {
            return MethodResult.of(false, reason(FabricatorRules.Result.NOT_A_RECIPE));
        }
        FabricatorRules.Result result = StorageCrafting.craft(level, fabricator, id, false);
        return result == FabricatorRules.Result.QUEUED ? MethodResult.of(true) : MethodResult.of(false, reason(result));
    }

    /**
     * What the storage touching it is short of for {@code recipe}, one {@code {name, count}} each, {@code count} being how many are missing,
     * and {@code accepts} (up to 16 item ids) when the ingredient takes more than one item, such as any planks, where {@code name} is one
     * of them. Empty when it has everything, or when the id is no recipe it runs. Dust is not counted.
     */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> getMissing(FabricatorBlockEntity fabricator, String recipe) throws LuaException {
        ResourceLocation id = recipeId(recipe);
        List<Map<String, Object>> lacking = new ArrayList<>();
        if (!(fabricator.getLevel() instanceof ServerLevel level)) {
            return lacking;
        }
        for (Fabricator.Need need : StorageCrafting.missing(level, fabricator, id)) {
            net.minecraft.world.item.ItemStack[] items = need.ingredient().getItems();
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("name", items.length == 0 ? "minecraft:air" : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(items[0].getItem()).toString());
            entry.put("count", need.missing());
            if (items.length > 1) {
                List<String> accepts = new ArrayList<>();
                for (int i = 0; i < items.length && accepts.size() < 16; i++) {
                    accepts.add(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(items[i].getItem()).toString());
                }
                entry.put("accepts", accepts);
            }
            lacking.add(entry);
        }
        return lacking;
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
