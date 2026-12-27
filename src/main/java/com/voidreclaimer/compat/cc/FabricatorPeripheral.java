package com.voidreclaimer.compat.cc;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.LuaValues;
import com.voidreclaimer.fabricator.Fabricator;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorJob;
import com.voidreclaimer.fabricator.FabricatorRules;
import com.voidreclaimer.fabricator.StockOrder;
import com.voidreclaimer.fabricator.StockOrders;
import com.voidreclaimer.fabricator.StorageCrafting;
import com.voidreclaimer.fabricator.StorageLinks;
import com.voidreclaimer.fabricator.TreePlanner;
import com.voidreclaimer.fabricator.TreeRecipes;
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
 * touching the Fabricator, with no body: so its dust comes from the dust sources touching the Fabricator or aboard its ship, and no body
 * energy; it uses the milestones and learned recipes of the player who placed the Fabricator, while they are in the game
 * ({@link com.voidreclaimer.fabricator.StorageCrafting}).
 * It can also give the Fabricator standing orders, which keep a stock in that storage ({@link #setStock}, {@link com.voidreclaimer.fabricator.StockOrders}).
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

    /** Where a job's items are paid from: {@code both} (the storage first, then a body: the default), {@code storage} or {@code body}. */
    @LuaFunction(mainThread = true)
    public final String getPayMode(FabricatorBlockEntity fabricator) {
        return fabricator.pay().getSerializedName();
    }

    /** Sets {@link #getPayMode}: {@code both}, {@code storage} or {@code body}. A computer's jobs are paid from the storage alone, so {@code body} leaves it none. */
    @LuaFunction(mainThread = true)
    public final void setPayMode(FabricatorBlockEntity fabricator, String mode) throws LuaException {
        com.voidreclaimer.fabricator.PayFrom parsed = com.voidreclaimer.fabricator.PayFrom.byName(mode);
        if (!parsed.getSerializedName().equals(mode)) {
            throw new LuaException("Not a pay mode: " + mode + " (both, storage or body)");
        }
        fabricator.setPay(parsed);
    }

    /** Where what a job makes goes: {@code slots} (the output slots: the default) or {@code storage} (into the storage, the slots when it is full). */
    @LuaFunction(mainThread = true)
    public final String getOutputMode(FabricatorBlockEntity fabricator) {
        return fabricator.outputTo().getSerializedName();
    }

    /** Sets {@link #getOutputMode}: {@code slots} or {@code storage}. */
    @LuaFunction(mainThread = true)
    public final void setOutputMode(FabricatorBlockEntity fabricator, String mode) throws LuaException {
        com.voidreclaimer.fabricator.OutputTo parsed = com.voidreclaimer.fabricator.OutputTo.byName(mode);
        if (!parsed.getSerializedName().equals(mode)) {
            throw new LuaException("Not an output mode: " + mode + " (slots or storage)");
        }
        fabricator.setOutputTo(parsed);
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
     * to give it back to. Returns false, with nothing changed, when the items would not all fit, or when the job took dust from a body (only
     * its owner cancels that job); a job paid from dust sources has its dust put back into the first with room for all of it.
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
     * the storage touching it. A job costs no body energy, and a recipe behind a milestone needs the player who placed the Fabricator to be in the game and to have reached it; it costs Forge Energy instead, {@code fabricator.fePerEnergy} for each unit of energy the recipe would cost a body, from the Fabricator's buffer and the batteries touching it; its dust is paid from the dust sources touching the Fabricator or aboard its ship. Returns
     * how many it queued, and, when that is fewer than asked for, why it stopped: {@code not_a_recipe}, {@code locked} (a recipe behind a
     * milestone the player who placed the Fabricator has not reached, or, in a world that limits crafting to known recipes, one they have
     * not learned; and any such recipe when nobody placed it or they are away), {@code queue_full}, {@code low_power} (not Forge Energy enough), {@code missing_dust}, {@code missing_items} or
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

    /** Why a tree can't be planned, as {@code false, reason, detail}: {@code no_pattern} ({@code name}, {@code missing}), {@code cycle} ({@code name}), {@code too_big} ({@code limit}), {@code bad_request}. */
    private static MethodResult whyNot(TreePlanner.Result why) {
        return switch (why) {
            case TreePlanner.Result.NoPattern none -> MethodResult.of(false, "no_pattern", Map.of("name", none.item(), "missing", none.missing()));
            case TreePlanner.Result.Cycle loop -> MethodResult.of(false, "cycle", Map.of("name", loop.item()));
            case TreePlanner.Result.TooBig big -> MethodResult.of(false, "too_big", Map.of("limit", TreeRecipes.MOST_RUNS));
            case TreePlanner.Result.BadRequest bad -> MethodResult.of(false, "bad_request");
            // A planned tree is a Ready quote and never gets here.
            case TreePlanner.Result.Planned planned -> MethodResult.of(false, "bad_request");
        };
    }

    private static List<Map<String, Object>> counted(Map<String, Long> counts) {
        List<Map<String, Object>> list = new ArrayList<>();
        counts.forEach((name, count) -> {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("name", name);
            entry.put("count", count);
            list.add(entry);
        });
        return list;
    }

    private static Map<String, Object> describe(TreeRecipes.Quote.Ready ready) {
        Map<String, Object> plan = new LinkedHashMap<>();
        plan.put("runs", ready.plan().runs());
        plan.put("ticks", ready.ticks());
        List<Map<String, Object>> steps = new ArrayList<>();
        for (TreeRecipes.Used used : ready.steps()) {
            Map<String, Object> step = new LinkedHashMap<>();
            step.put("recipe", used.known().pattern().recipe());
            step.put("name", used.known().pattern().item());
            step.put("made", used.known().pattern().made());
            step.put("runs", used.runs());
            steps.add(step);
        }
        plan.put("steps", steps);
        plan.put("takes", counted(ready.plan().take()));
        Map<String, Long> makes = new LinkedHashMap<>();
        for (net.minecraft.world.item.ItemStack made : ready.results()) {
            makes.merge(TreeRecipes.idOf(made), (long) made.getCount(), Long::sum);
        }
        plan.put("makes", counted(makes));
        plan.put("dust", ready.dust().total());
        return plan;
    }

    /**
     * What a tree of {@code count} (one when left out) of {@code item} would take and make: {@code true} and a table, or {@code false},
     * why and a detail ({@code no_pattern}: no saved pattern makes {@code name}, and {@code missing} of it are short; {@code cycle}; {@code too_big};
     * {@code no_room}: it makes more than the output holds; {@code missing_items}). The table has {@code runs}, {@code ticks} (the whole job),
     * {@code dust}, {@code steps} (each {@code recipe}, the item it makes ({@code name}), how many a run {@code made} and its {@code runs}),
     * {@code takes} and {@code makes} (each {@code name} and {@code count}), and the Forge Energy it would cost: {@code fe}, against
     * {@code feAvailable} (what the buffer and the batteries touching the Fabricator hold now) and {@code feBuffer} (the most the buffer
     * holds, so a job dearer than that can only be paid with a battery's help). Planned from the saved patterns a computer may use (the
     * milestones and learned recipes of the player who placed the Fabricator, while they are in the game) over what the storage touching the Fabricator holds; the queue and the dust are asked by {@link #queueTree}.
     */
    @LuaFunction(mainThread = true)
    public final MethodResult planTree(FabricatorBlockEntity fabricator, String item, Optional<Integer> count) throws LuaException {
        int wanted = count.orElse(1);
        if (wanted < 1) {
            throw new LuaException("The count must be at least 1");
        }
        ResourceLocation id = recipeId(item);
        if (!(fabricator.getLevel() instanceof ServerLevel level)) {
            return MethodResult.of(false, reason(FabricatorRules.Result.NOT_A_RECIPE));
        }
        return switch (StorageCrafting.quoteTree(level, fabricator, id, wanted)) {
            case TreeRecipes.Quote.Ready ready -> {
                Map<String, Object> plan = describe(ready);
                plan.put("fe", FabricatorRules.feCost(ready.energy(), Config.FABRICATOR_FE_PER_ENERGY.get()));
                plan.put("feAvailable", fabricator.availableEnergy());
                plan.put("feBuffer", fabricator.energyCapacity());
                yield MethodResult.of(true, plan);
            }
            case TreeRecipes.Quote.Cannot cannot -> whyNot(cannot.why());
            case TreeRecipes.Quote.NoRoom noRoom -> MethodResult.of(false, "no_room");
            case TreeRecipes.Quote.Short lacking -> MethodResult.of(false, reason(FabricatorRules.Result.MISSING_ITEMS));
        };
    }

    /**
     * Queues the tree {@link #planTree} describes as ONE job, paid from the storage touching the Fabricator, its dust from the dust sources
     * touching it or aboard its ship, and Forge Energy (from the buffer and the batteries touching it) in place of body energy: {@code true} and how many runs it is, or {@code false}, why and a detail, as
     * {@link #planTree} says, or {@code queue_full}, {@code low_power}, {@code missing_dust}, {@code refused} (an addon stopped it). Nothing is taken unless the
     * whole tree is queued.
     */
    @LuaFunction(mainThread = true)
    public final MethodResult queueTree(FabricatorBlockEntity fabricator, String item, Optional<Integer> count) throws LuaException {
        int wanted = count.orElse(1);
        if (wanted < 1) {
            throw new LuaException("The count must be at least 1");
        }
        ResourceLocation id = recipeId(item);
        if (!(fabricator.getLevel() instanceof ServerLevel level)) {
            return MethodResult.of(false, reason(FabricatorRules.Result.NOT_A_RECIPE));
        }
        return switch (StorageCrafting.queueTree(level, fabricator, id, wanted)) {
            case Fabricator.TreeOutcome.Queued queued -> MethodResult.of(true, queued.plan().runs());
            case Fabricator.TreeOutcome.Refused refused -> MethodResult.of(false, reason(refused.reason()));
            case Fabricator.TreeOutcome.Cannot cannot -> whyNot(cannot.why());
            case Fabricator.TreeOutcome.NoRoom noRoom -> MethodResult.of(false, "no_room");
        };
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

    /**
     * Gives the Fabricator a standing order: keep {@code keep} (1 or more) of what {@code recipe} makes in the storage touching it, and
     * queue a job (paid from that storage, as {@link #craft} is) whenever there are fewer; what its output and its queue hold counts. An
     * order for the same recipe is replaced. Returns true, or false and {@code disabled} when the config switches auto-crafting off
     * ({@code fabricator.stockOrders} is 0), or {@code too_many} when it holds as many orders as that allows (orders it can't read count).
     * Raises an error for a recipe the Fabricator doesn't run, or a {@code keep} out of range.
     */
    @LuaFunction(mainThread = true)
    public final MethodResult setStock(FabricatorBlockEntity fabricator, String recipe, int keep) throws LuaException {
        ResourceLocation id = recipeId(recipe);
        if (keep < 1 || keep > StockOrder.MAX_KEEP) {
            throw new LuaException("The amount to keep must be 1 to " + StockOrder.MAX_KEEP);
        }
        if (!(fabricator.getLevel() instanceof ServerLevel level) || StockOrders.made(level, id).isEmpty()) {
            throw new LuaException("Not a recipe the Fabricator runs: " + id);
        }
        int most = Config.FABRICATOR_STOCK_ORDERS.get();
        if (most == 0) {
            return MethodResult.of(false, "disabled");
        }
        return fabricator.setOrder(new StockOrder(id, keep), most) ? MethodResult.of(true) : MethodResult.of(false, "too_many");
    }

    /** Takes away the standing order for {@code recipe}: true, or false when it had none. */
    @LuaFunction(mainThread = true)
    public final boolean clearStock(FabricatorBlockEntity fabricator, String recipe) throws LuaException {
        return fabricator.clearOrder(recipeId(recipe));
    }

    /**
     * Its standing orders, in the order given, then how many saved orders it can't read (kept as saved, and counted against the most
     * there may be; {@link #clearUnreadStock} lets them go). The first is a list of {@code {recipe, name, keep, held, status}}. {@code name}
     * is what the recipe makes and {@code held} how many of it the storage, the output and the queue hold together. {@code status} is
     * {@code stocked} when that is enough, {@code making} when it is short but its jobs already in the queue are all it may have there,
     * {@code ready} when it is short and the next check queues a job, else why it can't, as {@link #canCraft} says ({@code missing_items},
     * {@code queue_full}, {@code not_a_recipe} for a recipe that is gone, ...). Orders may fill the whole queue.
     */
    @LuaFunction(mainThread = true)
    public final MethodResult getStock(FabricatorBlockEntity fabricator) {
        List<Map<String, Object>> standing = new ArrayList<>();
        if (fabricator.getLevel() instanceof ServerLevel level) {
            for (StockOrders.Standing each : StockOrders.standings(level, fabricator)) {
                Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("recipe", each.order().recipe().toString());
                net.minecraft.world.item.ItemStack made = StockOrders.made(level, each.order().recipe());
                entry.put("name", made.isEmpty() ? "minecraft:air" : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(made.getItem()).toString());
                entry.put("keep", each.order().keep());
                entry.put("held", each.held());
                entry.put("status", switch (each.state()) {
                    case STOCKED -> "stocked";
                    case MAKING -> "making";
                    case SHORT -> each.result() == FabricatorRules.Result.QUEUED ? "ready" : reason(each.result());
                });
                standing.add(entry);
            }
        }
        return MethodResult.of(standing, fabricator.unreadOrderCount());
    }

    /** Lets go of the standing orders it can't read, for good: how many it was. They are kept as saved until a script says so. */
    @LuaFunction(mainThread = true)
    public final int clearUnreadStock(FabricatorBlockEntity fabricator) {
        return fabricator.clearUnreadOrders();
    }

    /**
     * Saves a pattern for {@code recipe}: a recipe a whole tree of crafts may be planned from (Fabricator step 3, trees). It makes
     * nothing by itself. Saving one it holds already is true and changes nothing. Returns true, or false and {@code disabled} when the
     * config switches patterns off ({@code fabricator.patterns} is 0), or {@code too_many} when it holds as many as that allows (patterns
     * it can't read count). Raises an error for a recipe the Fabricator doesn't run. A computer has no body, so no milestone or learned
     * recipe is asked for.
     */
    @LuaFunction(mainThread = true)
    public final MethodResult savePattern(FabricatorBlockEntity fabricator, String recipe) throws LuaException {
        ResourceLocation id = recipeId(recipe);
        if (!(fabricator.getLevel() instanceof ServerLevel level) || StockOrders.made(level, id).isEmpty()) {
            throw new LuaException("Not a recipe the Fabricator runs: " + id);
        }
        int most = Config.FABRICATOR_PATTERNS.get();
        if (most == 0) {
            return MethodResult.of(false, "disabled");
        }
        return fabricator.savePattern(id, most) ? MethodResult.of(true) : MethodResult.of(false, "too_many");
    }

    /** Forgets the pattern saved for {@code recipe}: true, or false when it had none. */
    @LuaFunction(mainThread = true)
    public final boolean forgetPattern(FabricatorBlockEntity fabricator, String recipe) throws LuaException {
        return fabricator.forgetPattern(recipeId(recipe));
    }

    /**
     * Its saved patterns, in the order saved, then how many saved patterns it can't read (kept as saved, as a pack may bring their recipe
     * back, and counted against the most; {@link #clearUnreadSavedPatterns} lets them go). The first is a list of {@code {recipe, name}},
     * {@code name} being what the recipe makes, or {@code minecraft:air} for a recipe that is gone (its pattern stays in the list).
     */
    @LuaFunction(mainThread = true)
    public final MethodResult getSavedPatterns(FabricatorBlockEntity fabricator) {
        List<Map<String, Object>> patterns = new ArrayList<>();
        for (com.voidreclaimer.fabricator.SavedPattern each : fabricator.savedPatterns()) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("recipe", each.recipe().toString());
            net.minecraft.world.item.ItemStack made = fabricator.getLevel() instanceof ServerLevel level ? StockOrders.made(level, each.recipe()) : net.minecraft.world.item.ItemStack.EMPTY;
            entry.put("name", made.isEmpty() ? "minecraft:air" : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(made.getItem()).toString());
            patterns.add(entry);
        }
        return MethodResult.of(patterns, fabricator.unreadSavedPatternCount());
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

    /**
     * Whether the job in front is done and waits for room in the output; and, while the output goes into the storage and something waits
     * there that the storage did not take, why ({@code no_storage}, {@code no_place} or {@code full}) and the item's id.
     */
    @LuaFunction(mainThread = true)
    public final MethodResult isWaitingForRoom(FabricatorBlockEntity fabricator) {
        com.voidreclaimer.fabricator.StorageRefusal.Left kept = fabricator.keptOut();
        return !kept.says() ? MethodResult.of(fabricator.waitingForRoom()) : MethodResult.of(fabricator.waitingForRoom(), kept.why().id(),
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(kept.stack().getItem()).toString());
    }
}
