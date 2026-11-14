package com.voidreclaimer.fabricator;

import com.voidreclaimer.Config;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * Auto-crafting (Fabricator step 3, PR 4): a Fabricator keeps standing orders ({@link StockOrder}), each asking it to hold so many of
 * what a recipe makes in the storage touching it, and every {@code fabricator.stockTicks} it queues a job for each order that is short,
 * the way a computer does ({@link StorageCrafting}: paid from the storage alone, no body, so no dust, no milestone and no body energy).
 * What counts as held is what the storage touching it holds, plus what waits in its own output and what its queue is yet to make, so a
 * job already on its way is never ordered twice.
 *
 * <p>An order never queues more than one job a check and never has more than {@link #MOST_QUEUED_PER_ORDER} of its jobs waiting at
 * once, but orders may fill the whole queue (the owner's answer of 2026-11-14, "Let orders fill the queue": it kept the last place for a
 * player before), so a player or a computer finds a place when a job finishes or is cancelled. Each check starts from a different order,
 * so when the room is short no order is always the one left out.
 */
public final class StockOrders {
    /** The most jobs one order has in the queue at once: enough that the Fabricator never idles between a craft and the next check. */
    public static final int MOST_QUEUED_PER_ORDER = 2;

    private StockOrders() {}

    /** The item an order keeps: what {@code id} makes first, or empty when the Fabricator runs no such recipe (a pack removed it). */
    public static ItemStack made(ServerLevel level, ResourceLocation id) {
        RecipeHolder<FabricatingRecipe> own = Fabricator.fabricating(level, id);
        if (own != null) {
            return own.value().results().isEmpty() ? ItemStack.EMPTY : own.value().results().get(0).copyWithCount(1);
        }
        RecipeHolder<CraftingRecipe> holder = Fabricator.recipe(level, id);
        return holder == null ? ItemStack.EMPTY : holder.value().getResultItem(level.registryAccess()).copyWithCount(1);
    }

    /** Which of {@code size} orders a check numbered {@code round} looks at first: each in turn. */
    public static int first(long round, int size) {
        return size <= 0 ? 0 : (int) Math.floorMod(round, (long) size);
    }

    /** Whether {@code stack} is what an order for {@code item} keeps: the same item, and the same data when what it makes carries any. */
    private static boolean keeps(ItemStack item, ItemStack stack) {
        return stack.is(item.getItem()) && (item.getComponentsPatch().isEmpty() || ItemStack.isSameItemSameComponents(item, stack));
    }

    /**
     * How many of {@code item} the Fabricator counts as held: in the storage touching it (every slot of it, not only the ones a job could
     * pay from), in its output slots and in the results of the jobs in its queue. Items of the same kind count whatever their data, unless
     * what the recipe makes carries data of its own, and then only the same data counts.
     */
    public static int held(ServerLevel level, FabricatorBlockEntity fabricator, ItemStack item) {
        long count = StorageLinks.count(level, fabricator.getBlockPos(), stack -> keeps(item, stack));
        for (int slot = 0; slot < FabricatorBlockEntity.OUTPUT_SLOTS; slot++) {
            ItemStack stack = fabricator.output().getStackInSlot(slot);
            if (keeps(item, stack)) {
                count += stack.getCount();
            }
        }
        for (FabricatorJob job : fabricator.jobs()) {
            for (ItemStack stack : job.results()) {
                if (keeps(item, stack)) {
                    count += stack.getCount();
                }
            }
        }
        return (int) Math.min(count, Integer.MAX_VALUE);
    }

    /** How many jobs for {@code order} wait in the queue with no owner: the ones an order made, and a computer's for the same recipe. */
    public static int queuedFor(FabricatorBlockEntity fabricator, StockOrder order) {
        int queued = 0;
        for (FabricatorJob job : fabricator.jobs()) {
            if (job.owner().isEmpty() && job.recipe().equals(order.recipe())) {
                queued++;
            }
        }
        return queued;
    }

    /** What one order is doing: kept ({@link #STOCKED}), at work ({@link #MAKING}), or short, with what a craft would answer now. */
    public enum State {
        /** Enough is held, counting what is on its way. */
        STOCKED,
        /** Short, but its jobs already in the queue are all it may have there: the next one waits for one of them to finish. */
        MAKING,
        /** Short: {@link Standing#result()} says whether the next check queues a job ({@code QUEUED}) or why it can't. */
        SHORT
    }

    /** How one order stands: what is held, its state and, when it is short, what a craft would answer now. */
    public record Standing(StockOrder order, int held, State state, FabricatorRules.Result result) {}

    /** How each of {@code fabricator}'s orders stands now; for a computer to read. Queues nothing. */
    public static List<Standing> standings(ServerLevel level, FabricatorBlockEntity fabricator) {
        int room = Config.FABRICATOR_QUEUE.get();
        List<Standing> all = new ArrayList<>();
        for (StockOrder order : fabricator.orders()) {
            ItemStack item = made(level, order.recipe());
            if (item.isEmpty()) {
                all.add(new Standing(order, 0, State.SHORT, FabricatorRules.Result.NOT_A_RECIPE));
                continue;
            }
            int held = held(level, fabricator, item);
            if (held >= order.keep()) {
                all.add(new Standing(order, held, State.STOCKED, FabricatorRules.Result.QUEUED));
            } else if (queuedFor(fabricator, order) >= MOST_QUEUED_PER_ORDER) {
                all.add(new Standing(order, held, State.MAKING, FabricatorRules.Result.QUEUED));
            } else if (fabricator.jobs().size() >= room) {
                all.add(new Standing(order, held, State.SHORT, FabricatorRules.Result.QUEUE_FULL));
            } else {
                all.add(new Standing(order, held, State.SHORT, StorageCrafting.craft(level, fabricator, order.recipe(), false)));
            }
        }
        return all;
    }

    /**
     * One check, number {@code round}: queues a job for each order that is short, at most one each and never past its share of the queue,
     * starting from a different order each round, until the queue is full. What a job can't be
     * queued for (items missing, a recipe gone, an addon's veto) waits for the next check. What an order holds is counted afresh for each
     * order, as a job queued for one may have taken what another counted.
     */
    public static void run(ServerLevel level, FabricatorBlockEntity fabricator, long round) {
        List<StockOrder> orders = fabricator.orders();
        if (orders.isEmpty() || Config.FABRICATOR_STOCK_ORDERS.get() == 0) {
            return;
        }
        int room = Config.FABRICATOR_QUEUE.get();
        int start = first(round, orders.size());
        for (int i = 0; i < orders.size(); i++) {
            if (fabricator.jobs().size() >= room) {
                return;
            }
            StockOrder order = orders.get((start + i) % orders.size());
            ItemStack item = made(level, order.recipe());
            if (!item.isEmpty() && queuedFor(fabricator, order) < MOST_QUEUED_PER_ORDER && held(level, fabricator, item) < order.keep()) {
                StorageCrafting.craft(level, fabricator, order.recipe(), true);
            }
        }
    }
}
