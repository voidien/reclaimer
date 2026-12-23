package com.voidreclaimer.fabricator;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.voidreclaimer.Config;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModCodecs;
import com.voidreclaimer.registry.SavedStacks;
import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * A Fabricator: a queue of crafting jobs, paid for when queued ({@link Fabricator#queue}), worked one at a time, and nine output slots
 * that funnels and hoppers can empty. A job that is done waits until all it makes fits in the output, so nothing is ever thrown out.
 * {@link Clearable}, so a Sable ship that lifts it (or sets it down) empties the old block before removing it, after copying it: the
 * drops on a break would otherwise come twice.
 */
public class FabricatorBlockEntity extends BlockEntity implements IHaveGoggleInformation, MachineGoggles.Readout, Clearable,
        com.voidreclaimer.api.link.FarScreenHost, com.voidreclaimer.api.control.OwnedBlock {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    public static final int OUTPUT_SLOTS = 9;
    private static final String JOBS = "jobs";
    private static final String OUTPUT = "output";
    private static final String ENERGY = "energy";
    private static final String PATTERN = "pattern";
    /** Where a job's items are paid from ({@link PayFrom}) and where what it makes goes ({@link OutputTo}), by name; both absent in an old save. */
    /** The update tag's key for where a job is paid from ({@link PayFrom}); a stand-in far block for a debug screen is given it. */
    public static final String PAY = "pay";
    private static final String OUTPUT_TO = "output_to";
    /** In an update tag only: how many pattern cells the server keeps unread. */
    private static final String PATTERN_KEPT = "pattern_kept";
    private static final String UNREAD_OUTPUT = "unread_output";
    /** The standing orders ({@link StockOrder}); never sent to the client. */
    private static final String STOCK = "stock";
    /** What wraps a {@code stock} tag that is no list, kept whole beside the orders that were read. */
    private static final String UNREAD_STOCK = "unread_stock";
    /** The saved patterns ({@link SavedPattern}); never in an update tag: a screen's Patterns tab is sent them by its menu. */
    private static final String SAVED_PATTERNS = "saved_patterns";
    /** Who placed it (a UUID): whose learned recipes a computer's job may use when the world limits crafting. Never sent to a client. */
    private static final String OWNER = "owner";
    /** What wraps a {@code saved_patterns} tag that is no list, kept whole beside the patterns that were read. */
    private static final String UNREAD_SAVED_PATTERNS = "unread_saved_patterns";
    /** Only in what the client is sent: how many saved things the server keeps unread, for the goggles line. Never saved. */
    private static final String UNREAD_HELD = "unread_held";
    /** Only in what the client is sent: how many standing orders the block holds, for the goggles line (the orders themselves stay on the server). Never saved. */
    private static final String ORDERS_HELD = "orders_held";
    /** Only in what the client is sent: the output slot the last push into storage left something in, and why. Never saved. */
    private static final String KEPT_SLOT = "kept_slot";
    private static final String KEPT_WHY = "kept_why";
    public static final int PATTERN_SLOTS = 9;
    /** A job that can't be read (its recipe id broken, say) is kept as saved, after the rest, so nothing it holds is lost (rule 9). */
    private static final Codec<ModCodecs.Kept<FabricatorJob>> JOBS_CODEC = ModCodecs.keepingUnread(FabricatorJob.CODEC, "a Fabricator job");
    /** Standing orders that can't be read (an id broken, a number out of range), as saved: written back after the rest, untouched. */
    private static final Codec<ModCodecs.Kept<StockOrder>> STOCK_CODEC = ModCodecs.keepingUnread(StockOrder.CODEC, "a Fabricator stock order");
    /** Saved patterns that can't be read, as saved, the same way. */
    private static final Codec<ModCodecs.Kept<SavedPattern>> SAVED_CODEC = ModCodecs.keepingUnread(SavedPattern.CODEC, "a Fabricator pattern");
    /** Ticks between checks of what the goggles show, which go to the client only when they change. */
    private static final int SYNC_TICKS = 20;

    private final List<FabricatorJob> jobs = new ArrayList<>();
    /**
     * Its standing orders, in the order they were given: each keeps so many of what a recipe makes in the storage touching it, and
     * {@link StockOrders} queues a job when there are fewer. Saved with the block, like the pattern: never dropped, spent or reached by pipes.
     */
    private final List<StockOrder> orders = new ArrayList<>();
    /** Orders that couldn't be read, as saved. */
    private final List<Tag> unreadOrders = new ArrayList<>();
    /**
     * The patterns it has saved, in the order they were saved: the recipes a tree of crafts may be planned from ({@link SavedPattern}).
     * Saved with the block like its orders, and not sent with its updates: a screen's Patterns tab is sent them by its menu.
     */
    private final List<SavedPattern> savedPatterns = new ArrayList<>();
    /** Saved patterns that couldn't be read, as saved: never sent to a client. */
    private final List<Tag> unreadSavedPatterns = new ArrayList<>();
    /** Counts every change to the saved patterns, readable or not (and every load): a screen's menu sends them again when this moves. Never saved. */
    private int patternsRevision;
    /** Counts every change to the standing orders, readable or not (and every load), the way {@link #patternsRevision} does the patterns. Never saved. */
    private int ordersRevision;
    /** Jobs that couldn't be read, as saved: written back after the rest, untouched. */
    private final List<Tag> unreadJobs = new ArrayList<>();
    /**
     * Items for the output that couldn't be read (their mod gone), as saved: from the output itself, or what a job delivered or gave
     * back. Written back, and put into the output once they can be read and there is room (extensibility rule 9).
     */
    private final List<Tag> unreadOutput = new ArrayList<>();
    private final ItemStackHandler output = new ItemStackHandler(OUTPUT_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            roomChanged = true;
            unreadRoom = true;
            pushWait = 0;
            setChanged();
        }
    };
    /** Whether the output has changed since a done job last found no room, so a waiting job looks again only then. */
    private boolean roomChanged = true;
    private PayFrom pay = PayFrom.BOTH;
    private OutputTo outputTo = OutputTo.SLOTS;
    /** How many pushes into storage to skip, after one that moved nothing. Never saved. */
    private int pushWait;
    /** The last push into storage, for {@code fabricator info}; null until one since the block loaded. Never saved. */
    @javax.annotation.Nullable
    private LastPush lastPush;

    /**
     * A push of the output into storage: the game time, how many items it moved, and the first output slot it left something in, with one
     * of the item and why (-1 and {@link StorageRefusal.Left#NOTHING} when it left nothing).
     */
    public record LastPush(long tick, int moved, int slot, StorageRefusal.Left left) {}

    @javax.annotation.Nullable
    public LastPush lastPush() {
        return lastPush;
    }
    /**
     * Whether {@link #unreadOutput} should be looked at again on the server's next tick, for items that can be read again and now fit:
     * after a load, and whenever the output changes. Never in the load itself, which the client runs too.
     */
    private boolean unreadRoom = true;
    /** The player who placed it, if one did: a computer's job may use the recipes this player has learned when the world limits crafting to known ones. */
    @javax.annotation.Nullable
    private java.util.UUID owner;
    /** Forge Energy stored: a tick's worth makes a tick of work {@code feSpeed} times as much (the owner's answer of 2026-11-04). */
    private int stored;
    /** Whether the last tick of work ran on power, for the screen and the goggles. */
    private boolean powered;
    private final net.neoforged.neoforge.energy.IEnergyStorage energy = new Energy();
    /**
     * The pattern laid out in its Grid (the owner's answers of 2026-11-04): ghost items, one each, that pick a crafting recipe by its
     * layout. Not items: never dropped, spent or reached by pipes. Saved, so a station's Fabricator keeps it, the start of patterns for
     * auto-crafting.
     */
    private final net.minecraft.core.NonNullList<ItemStack> pattern = net.minecraft.core.NonNullList.withSize(PATTERN_SLOTS, ItemStack.EMPTY);
    /**
     * The pattern's saved ghosts that can't be read whole (a mod gone), as saved, each with its {@code Slot}: written back until that cell is
     * laid again or emptied. While any is kept the pattern runs no recipe, which would be another one with that cell empty.
     */
    private final List<CompoundTag> keptPattern = new ArrayList<>();
    /** On a client, how many cells the server keeps unread, as it said: the client is never sent them. */
    private int patternKeptSeen;
    private final IItemHandler takeOnly = new TakeOnly();
    /** What the client was last sent for the goggles, so an unchanged Fabricator sends nothing. */
    private int sent = -1;
    /** The server's {@link #unreadHeld} as last sent; 0 on the server itself, whose saves never carry it. */
    private int unreadSeen;
    /** On the client: how many standing orders the server said the block holds, for the goggles line; the server counts its own list. */
    private int ordersSeen;
    /** On the client: the output slot the server's last push left something in, and why, as the server said ({@link #keptOut}). */
    private int keptSlotSeen = -1;
    private StorageRefusal keptWhySeen = StorageRefusal.NONE;

    public FabricatorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FABRICATOR.get(), pos, state);
    }

    /** The queue, the job being worked first. */
    public List<FabricatorJob> jobs() {
        return List.copyOf(jobs);
    }

    /** Where a job's items are paid from. */
    public PayFrom pay() {
        return pay;
    }

    public void setPay(PayFrom mode) {
        if (mode != pay) {
            pay = mode;
            setChanged();
            tellClients();
        }
    }

    /** Where what a job makes goes. */
    public OutputTo outputTo() {
        return outputTo;
    }

    public void setOutputTo(OutputTo mode) {
        if (mode != outputTo) {
            outputTo = mode;
            roomChanged = true;
            pushWait = 0;
            setChanged();
            tellClients();
        }
    }

    /** Its standing orders, in the order they were given. */
    public List<StockOrder> orders() {
        return List.copyOf(orders);
    }

    /**
     * Gives an order, replacing the one for the same recipe (in its place) or, when there is none, adding it last. False, and nothing
     * changed, when it would be more than {@code most} orders; an order already saved but unread counts against that, so a pack
     * can't be filled past it by saves.
     */
    public boolean setOrder(StockOrder order, int most) {
        for (int i = 0; i < orders.size(); i++) {
            if (orders.get(i).recipe().equals(order.recipe())) {
                // Giving the same order again changes nothing: no revision, so a screen is not sent the list again.
                if (!orders.get(i).equals(order)) {
                    orders.set(i, order);
                    ordersRevision++;
                    setChanged();
                }
                return true;
            }
        }
        if (orders.size() + unreadOrders.size() >= most) {
            return false;
        }
        orders.add(order);
        ordersRevision++;
        setChanged();
        return true;
    }

    /** Takes away the order for {@code recipe}; false when there was none. */
    public boolean clearOrder(ResourceLocation recipe) {
        boolean removed = orders.removeIf(order -> order.recipe().equals(recipe));
        if (removed) {
            ordersRevision++;
            setChanged();
        }
        return removed;
    }

    /** Moves whenever the standing orders or their unread count change, so a menu can tell cheaply that it should send them again. */
    public int ordersRevision() {
        return ordersRevision;
    }

    /** How many saved orders can't be read and are kept as saved: they count against the most orders there may be. */
    public int unreadOrderCount() {
        return unreadOrders.size();
    }

    /** Lets go of the orders that can't be read, for good (a script's choice, once it has seen they are no use); how many it was. */
    public int clearUnreadOrders() {
        int removed = unreadOrders.size();
        if (removed > 0) {
            unreadOrders.clear();
            ordersRevision++;
            setChanged();
        }
        return removed;
    }

    /** The patterns it has saved, in the order they were saved. */
    public List<SavedPattern> savedPatterns() {
        return List.copyOf(savedPatterns);
    }

    /** Whether it has saved a pattern for {@code recipe}. */
    public boolean hasSavedPattern(ResourceLocation recipe) {
        return savedPatterns.stream().anyMatch(pattern -> pattern.recipe().equals(recipe));
    }

    /**
     * Saves a pattern for {@code recipe}, last. True when it holds one for it afterwards (saving a recipe it already holds changes
     * nothing); false, and nothing changed, when it would be more than {@code most} patterns. A pattern already saved but unread counts
     * against that, so a pack can't be filled past it by saves. The caller has checked the Fabricator runs the recipe.
     */
    public boolean savePattern(ResourceLocation recipe, int most) {
        if (hasSavedPattern(recipe)) {
            return true;
        }
        if (savedPatterns.size() + unreadSavedPatterns.size() >= most) {
            return false;
        }
        savedPatterns.add(new SavedPattern(recipe));
        patternsRevision++;
        setChanged();
        return true;
    }

    /** Forgets the pattern for {@code recipe}; false when there was none. */
    public boolean forgetPattern(ResourceLocation recipe) {
        boolean removed = savedPatterns.removeIf(pattern -> pattern.recipe().equals(recipe));
        if (removed) {
            patternsRevision++;
            setChanged();
        }
        return removed;
    }

    /** Moves whenever the saved patterns or their unread count change, so a menu can tell cheaply that it should send them again. */
    public int patternsRevision() {
        return patternsRevision;
    }

    /** How many saved patterns can't be read and are kept as saved: they count against the most patterns there may be. */
    public int unreadSavedPatternCount() {
        return unreadSavedPatterns.size();
    }

    /** Lets go of the saved patterns that can't be read, for good (a script's choice, once it has seen they are no use); how many it was. */
    public int clearUnreadSavedPatterns() {
        int removed = unreadSavedPatterns.size();
        if (removed > 0) {
            unreadSavedPatterns.clear();
            patternsRevision++;
            setChanged();
        }
        return removed;
    }

    /** The output slots, for the screen and the block's drops. */
    public ItemStackHandler output() {
        return output;
    }

    /** The output for pipes, funnels and hoppers: they take what's made, and nothing goes in. */
    public IItemHandler takeOnly() {
        return takeOnly;
    }

    /** Forge Energy input from any side; nothing can be taken out. */
    public net.neoforged.neoforge.energy.IEnergyStorage energy() {
        return energy;
    }

    public int storedEnergy() {
        return stored;
    }

    public int energyCapacity() {
        return Config.FABRICATOR_FE_BUFFER.get();
    }

    /** Whether its last tick of work ran on power. */
    public boolean powered() {
        return powered;
    }

    /** The player who placed it, when one did (it was placed by a machine, by a command, or before it remembered). */
    @Override
    public java.util.Optional<java.util.UUID> owner() {
        return java.util.Optional.ofNullable(owner);
    }

    /** Sets who placed it ({@link FabricatorBlock#setPlacedBy}); {@code null} for nobody. */
    public void setOwner(@javax.annotation.Nullable java.util.UUID id) {
        owner = id;
        setChanged();
    }

    /**
     * The Forge Energy a job queued with no body can be paid with now: what the buffer holds, and what the batteries touching it would give
     * (energy storage in the blocks around it that lets energy be taken out: a battery, a generator's own store). A long: it is a sum.
     */
    public long availableEnergy() {
        return (long) stored + pullFromBatteries(Integer.MAX_VALUE, true);
    }

    /**
     * Spends {@code fe} Forge Energy on a job queued with no body (the owner's answer of 2026-11-14: a computer's job is charged to the
     * buffer, and a standing order's draws on batteries): from the buffer first, then for what it lacks from the batteries touching it.
     * All or nothing: false, and nothing taken, when they hold too little. Nought is free.
     */
    public boolean spendEnergy(int fe) {
        if (fe <= 0) {
            return true;
        }
        int fromBuffer = Math.min(stored, fe);
        int lacking = fe - fromBuffer;
        if (lacking > 0 && pullFromBatteries(lacking, true) < lacking) {
            return false;
        }
        if (lacking > 0) {
            int drawn = pullFromBatteries(lacking, false);
            if (drawn < lacking) {
                // A battery gave less than it said it would: what it did give is kept in the buffer, not lost, and the job is not paid.
                refundEnergy(drawn);
                return false;
            }
        }
        stored -= fromBuffer;
        setChanged();
        return true;
    }

    /**
     * Puts back Forge Energy {@link #spendEnergy} took for a job that was then not queued: into the buffer, up to what it holds at most,
     * and what does not fit there into the batteries touching it, which gave it (a job dearer than the buffer drew on them): a refund
     * never destroys the energy a battery gave.
     */
    public void refundEnergy(int fe) {
        if (fe <= 0) {
            return;
        }
        int toBuffer = Math.max(0, Math.min(fe, energyCapacity() - stored));
        stored += toBuffer;
        int rest = fe - toBuffer;
        for (net.neoforged.neoforge.energy.IEnergyStorage battery : batteries()) {
            if (rest <= 0) {
                break;
            }
            if (battery.canReceive()) {
                rest -= Math.max(0, battery.receiveEnergy(rest, false));
            }
        }
        setChanged();
    }

    /**
     * The energy storage in the blocks touching it that lets energy be taken out (a battery, a generator's own store), each once: a
     * multiblock touching it on several faces offers the same store on each, and counted on every face it would be asked for what it
     * holds again. The Fabricator's own input takes none out, so two of them touching never feed each other.
     */
    private List<net.neoforged.neoforge.energy.IEnergyStorage> batteries() {
        List<net.neoforged.neoforge.energy.IEnergyStorage> found = new ArrayList<>();
        if (!(level instanceof net.minecraft.server.level.ServerLevel server)) {
            return found;
        }
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
            net.minecraft.core.BlockPos at = worldPosition.relative(side);
            if (!server.isLoaded(at)) {
                continue;
            }
            net.neoforged.neoforge.energy.IEnergyStorage battery = server.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, at, side.getOpposite());
            if (battery != null && battery.canExtract() && found.stream().noneMatch(other -> other == battery)) {
                found.add(battery);
            }
        }
        return found;
    }

    /**
     * Draws up to {@code want} Forge Energy from the energy storage in the blocks touching it that lets energy be taken out
     * ({@link #batteries}), and answers how much it gave (or would give, when {@code simulate}). Not into the buffer: a caller spends what
     * it draws.
     */
    private int pullFromBatteries(int want, boolean simulate) {
        if (want <= 0) {
            return 0;
        }
        long got = 0;
        for (net.neoforged.neoforge.energy.IEnergyStorage battery : batteries()) {
            if (got >= want) {
                break;
            }
            got += Math.max(0, battery.extractEnergy((int) Math.min(Integer.MAX_VALUE, want - got), simulate));
        }
        return (int) Math.min(Integer.MAX_VALUE, got);
    }

    /** The pattern's ghost items, row by row from the top left. */
    public List<ItemStack> pattern() {
        return pattern.stream().map(ItemStack::copy).toList();
    }

    /** Lays a ghost of {@code stack} (one, whatever the count) in cell {@code slot}, or empties it; {@code slot} -1 empties them all. */
    public void setPattern(int slot, ItemStack stack) {
        if (slot == -1) {
            java.util.Collections.fill(pattern, ItemStack.EMPTY);
            keptPattern.clear();
        } else if (slot >= 0 && slot < PATTERN_SLOTS) {
            pattern.set(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
            keptPattern.removeIf(kept -> (kept.getByte("Slot") & 255) == slot);
        } else {
            return;
        }
        setChanged();
        tellClients();
    }

    /** The crafting recipe the pattern lays out, if the Fabricator runs it, or null. */
    @javax.annotation.Nullable
    public net.minecraft.world.item.crafting.RecipeHolder<net.minecraft.world.item.crafting.CraftingRecipe> patternRecipe() {
        return keepsPatternCells() ? null : patternRecipe(level, pattern);
    }

    /** Whether it keeps a pattern cell it can't read, as saved: the pattern runs no recipe until that cell is laid again or emptied. Either side. */
    public boolean keepsPatternCells() {
        return !keptPattern.isEmpty() || patternKeptSeen > 0;
    }

    /** The crafting recipe a 3 x 3 {@code pattern} lays out in {@code level}, if the Fabricator runs it, or null. */
    @javax.annotation.Nullable
    public static net.minecraft.world.item.crafting.RecipeHolder<net.minecraft.world.item.crafting.CraftingRecipe> patternRecipe(@javax.annotation.Nullable Level level, List<ItemStack> pattern) {
        if (level == null || pattern.size() != PATTERN_SLOTS || pattern.stream().allMatch(ItemStack::isEmpty)) {
            return null;
        }
        var input = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, pattern);
        return level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, level)
                .filter(holder -> Fabricator.runs(holder.value(), level.registryAccess()))
                .orElse(null);
    }

    void add(FabricatorJob job) {
        jobs.add(job);
        setChanged();
        tellClients();
    }

    FabricatorJob remove(int index) {
        FabricatorJob job = jobs.remove(index);
        roomChanged = true;
        setChanged();
        tellClients();
        return job;
    }

    /**
     * What a cancel of {@code job} leaves for whoever cancels. What the storage paid goes back into the storage touching the Fabricator
     * or aboard its ship, as far as it has room now ({@link JobReturn}: each item back to where it came from, the owner's answer of
     * 2026-11-14), a container that holds the item first and then any with room ({@link StorageLinks#putBack}). The body's own
     * items and what the storage could not take go to {@code rest}, all of them before anyone is told what went into the storage.
     */
    void giveBack(FabricatorJob job, java.util.function.Consumer<ItemStack> rest) {
        JobReturn.Split split = JobReturn.split(job.paid(), job.fromStorage());
        split.body().forEach(rest);
        if (level == null) {
            split.storage().forEach(rest);
        } else if (!split.storage().isEmpty()) {
            StorageLinks.putBack(level, worldPosition, split.storage(), rest);
        }
    }

    /**
     * Cancels job {@code index} for a computer, which has no body to give the items back to: what the storage paid goes back into the
     * storage as far as it has room, and the rest into the output. Refused, with nothing changed, unless the output could hold all of
     * what the job took (whatever the storage then has no room for must go there, and a storage can't be asked in advance how two stacks
     * will share its last slot), or when the job took dust from a body (only that body holds it). A job a computer's or a standing
     * order's dust was paid for, from the blocks touching the Fabricator or aboard its ship and the players standing near, has what a
     * block paid put back into the first of them with room for all of it ({@link JobDust}), and is refused when none has; what a
     * player's reserve paid goes back to that player, now or at their next login, never to a block or to a bystander.
     */
    public boolean cancelIntoOutput(int index) {
        if (index < 0 || index >= jobs.size() || !fits(jobs.get(index).paid())) {
            return false;
        }
        FabricatorJob cancelled = jobs.get(index);
        if (!cancelled.dust().isFree()) {
            if (cancelled.owner().isPresent() || !(level instanceof ServerLevel server) || !JobDust.refundBlocks(server, worldPosition, cancelled)) {
                return false;
            }
        }
        FabricatorJob job = remove(index);
        if (job.owner().isEmpty() && level instanceof ServerLevel server) {
            JobDust.owePlayers(server.getServer(), job);
        }
        giveBack(job, rest -> {
            ItemStack over = ItemHandlerHelper.insertItemStacked(output, rest, false);
            if (!over.isEmpty() && level != null) {
                // The output could hold everything the job took, so this is only a handler that changed under us: never lost.
                Fabricator.spillAt(level, this).accept(over);
            }
        });
        keepUnread(job.unreadPaid());
        return true;
    }

    /**
     * Keeps items that can't be read, as saved, with the output: a cancelled or finished job's, to wait for their mod (and the
     * debug command's, {@code fabricator unreadable}).
     */
    public void keepUnread(List<Tag> items) {
        if (!items.isEmpty()) {
            items.forEach(item -> unreadOutput.add(item.copy()));
            setChanged();
        }
    }

    /** Its jobs that can't be read, as saved, copied: for the item census, which counts what each took. */
    public List<Tag> unreadJobs() {
        return unreadJobs.stream().map(Tag::copy).toList();
    }

    /** The items it keeps for the output that can't be read, as saved, copied: for the item census. */
    public List<Tag> unreadOutput() {
        return unreadOutput.stream().map(Tag::copy).toList();
    }

    /** How many saved things it holds that can't be read: jobs, and items a job took or the output holds. A break loses them. */
    public int unreadHeld() {
        return unreadJobs.size() + unreadOutput.size() + jobs.stream().mapToInt(job -> job.unreadPaid().size()).sum();
    }

    /** Whether the job in front is done and waits for room in the output. */
    public boolean waitingForRoom() {
        return !jobs.isEmpty() && jobs.get(0).isDone() && !fits(jobs.get(0).delivers());
    }

    /**
     * What waits in the output because the storage did not take it, and why, while the output goes into the storage: the first such slot of
     * the last push. {@link StorageRefusal.Left#NOTHING} when nothing does, and once that slot is empty.
     */
    public StorageRefusal.Left keptOut() {
        int slot = lastPush == null ? keptSlotSeen : lastPush.slot();
        if (outputTo != OutputTo.STORAGE || slot < 0 || slot >= OUTPUT_SLOTS) {
            return StorageRefusal.Left.NOTHING;
        }
        StorageRefusal.Left kept = new StorageRefusal.Left(lastPush == null ? keptWhySeen : lastPush.left().why(), output.getStackInSlot(slot));
        return kept.says() ? kept : StorageRefusal.Left.NOTHING;
    }

    /** Empties it without dropping anything: Sable calls this on the old block once it has copied it into a ship, or out of one. */
    @Override
    public void clearContent() {
        jobs.clear();
        unreadJobs.clear();
        unreadOutput.clear();
        for (int slot = 0; slot < OUTPUT_SLOTS; slot++) {
            output.setStackInSlot(slot, ItemStack.EMPTY);
        }
    }

    /** How many items wait in the output to be taken. */
    public int itemsToTake() {
        int count = 0;
        for (int slot = 0; slot < OUTPUT_SLOTS; slot++) {
            count += output.getStackInSlot(slot).getCount();
        }
        return count;
    }

    /** Whether all of {@code stacks} would go into the output together. */
    private boolean fits(List<ItemStack> stacks) {
        ItemStackHandler trial = new ItemStackHandler(OUTPUT_SLOTS);
        for (int slot = 0; slot < OUTPUT_SLOTS; slot++) {
            trial.setStackInSlot(slot, output.getStackInSlot(slot).copy());
        }
        return fitsIn(trial, stacks);
    }

    /** Whether all of {@code stacks} would go into an empty output: a job that never could would hold the queue for ever. */
    public static boolean fitsEmpty(List<ItemStack> stacks) {
        return fitsIn(new ItemStackHandler(OUTPUT_SLOTS), stacks);
    }

    private static boolean fitsIn(ItemStackHandler trial, List<ItemStack> stacks) {
        for (ItemStack stack : stacks) {
            if (!ItemHandlerHelper.insertItemStacked(trial, stack.copy(), false).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, FabricatorBlockEntity fabricator) {
        if (fabricator.unreadRoom) {
            fabricator.unreadRoom = false;
            fabricator.bringBackReadable(level.registryAccess());
        }
        if (!fabricator.jobs.isEmpty()) {
            FabricatorJob head = fabricator.jobs.get(0);
            if (!head.isDone()) {
                int perTick = Config.FABRICATOR_FE_PER_TICK.get();
                fabricator.powered = FabricatorRules.powered(fabricator.stored, perTick);
                if (fabricator.powered) {
                    fabricator.stored -= perTick;
                }
                head = head.advanced(fabricator.powered ? Config.FABRICATOR_FE_SPEED.get() : 1);
                fabricator.jobs.set(0, head);
                fabricator.roomChanged |= head.isDone();
                fabricator.setChanged();
            }
            if (head.isDone() && fabricator.roomChanged) {
                fabricator.roomChanged = false;
                if (fabricator.fits(head.delivers())) {
                    if (head.results().isEmpty() && !head.dust().isFree()) {
                        LOGGER.warn("A Fabricator job at {} makes what can't be read back ({}): it gives back its items, and its dust {} to whoever paid it",
                                pos, head.recipe(), head.dust().amounts());
                        if (level.getServer() != null && head.owner().isPresent()) {
                            DustOwed.owe(level.getServer(), head.owner().get(), head.dust());
                        } else if (level instanceof ServerLevel server && head.owner().isEmpty() && !JobDust.refund(server, pos, head)) {
                            // A job nobody queued by hand: each player has their share back; what its tanks paid is lost when none has room for it.
                            LOGGER.warn("A Fabricator at {} loses the dust {} of a job its tanks paid for: none has room", pos, JobDust.blocksPart(head).amounts());
                        }
                    }
                    List<ItemStack> delivered = head.delivers().stream().map(ItemStack::copy).toList();
                    if (!head.results().isEmpty() && level instanceof ServerLevel server) {
                        Fabricator.credit(server, head, delivered.get(0));
                    }
                    for (ItemStack stack : delivered) {
                        ItemHandlerHelper.insertItemStacked(fabricator.output, stack.copy(), false);
                    }
                    fabricator.keepUnread(head.unreadDelivers());
                    if (level instanceof ServerLevel server) {
                        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
                                new com.voidreclaimer.api.event.FabricatorJobFinishedEvent(server, pos, head.recipe(), head.owner(), delivered));
                    }
                    fabricator.jobs.remove(0);
                    fabricator.roomChanged = true;
                    fabricator.setChanged();
                    fabricator.tellClients();
                }
            }
        }
        if (fabricator.outputTo == OutputTo.STORAGE && level instanceof ServerLevel && level.getGameTime() % PUSH_TICKS == 0
                && fabricator.itemsToTake() > 0) {
            if (fabricator.pushWait > 0) {
                fabricator.pushWait--;
            } else if (!fabricator.pushOutput(level)) {
                fabricator.pushWait = PUSH_IDLE_ROUNDS;
            }
        }
        if (!fabricator.orders.isEmpty() && level instanceof ServerLevel server
                && FabricatorRules.stockDue(level.getGameTime(), pos.asLong(), Config.FABRICATOR_STOCK_TICKS.get())) {
            StockOrders.run(server, fabricator, FabricatorRules.stockRound(level.getGameTime(), pos.asLong(), Config.FABRICATOR_STOCK_TICKS.get()));
        }
        if (level.getGameTime() % SYNC_TICKS == 0) {
            int shown = MachineGoggles.shown(fabricator::addMachineLines);
            if (shown != fabricator.sent) {
                fabricator.sent = shown;
                fabricator.tellClients();
            }
        }
    }

    /** How often, in ticks, a Fabricator whose output goes to storage empties its output slots into it. */
    static final int PUSH_TICKS = 5;
    /**
     * After a push that moved nothing (the storage is full, its labels have no place for it, or there is none), this many pushes are skipped, so a full storage is looked
     * through about once a second and not every {@value #PUSH_TICKS} ticks; new items in the output end the wait.
     */
    static final int PUSH_IDLE_ROUNDS = 4;

    /**
     * Moves what is in the output slots into the storage touching the Fabricator, or aboard its ship, as far as it has a place for it; what
     * has none stays in the slots. The labels say where it goes, then the containers that already hold the item ({@link StoragePut}, one look
     * for the whole push). The storage is asked first (a simulated insert), so a full storage costs no take and put back and
     * raises no change signal, and what is taken from a slot is exactly what the storage said it could hold. Returns whether anything moved.
     */
    boolean pushOutput(Level level) {
        StoragePut storage = new StoragePut(level, worldPosition);
        boolean moved = false;
        int movedItems = 0;
        int keptSlot = -1;
        StorageRefusal.Left left = StorageRefusal.Left.NOTHING;
        for (int slot = 0; slot < OUTPUT_SLOTS; slot++) {
            ItemStack held = output.getStackInSlot(slot);
            if (held.isEmpty()) {
                continue;
            }
            int fits = held.getCount() - storage.insert(held, true).getCount();
            if (keptSlot < 0 && storage.why() != StorageRefusal.NONE) {
                keptSlot = slot;
                left = new StorageRefusal.Left(storage.why(), held);
            }
            if (fits <= 0) {
                continue;
            }
            ItemStack taken = output.extractItem(slot, fits, false);
            int took = taken.getCount();
            taken = storage.insert(taken, false);
            moved |= taken.getCount() < took;
            movedItems += took - taken.getCount();
            if (!taken.isEmpty()) {
                // A container took less than it said it would. The rest goes back into the output, and, if even that has no room
                // (a handler that was wrong twice), beside the Fabricator: never lost.
                ItemStack back = ItemHandlerHelper.insertItemStacked(output, taken, false);
                if (!back.isEmpty()) {
                    Fabricator.spillAt(level, this).accept(back);
                }
            }
        }
        lastPush = new LastPush(level.getGameTime(), movedItems, keptSlot, left);
        if (moved) {
            roomChanged = true;
            setChanged();
        }
        storage.tell();
        return moved;
    }

    /** Sends the client what the goggles show, unless this is a ship's old place that Sable has emptied. */
    private void tellClients() {
        if (level instanceof ServerLevel server && !Ships.lingering(server, worldPosition)) {
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    /** None for a spectator, who hears vanilla's "can't open": a spectator neither crafts nor takes. */
    @javax.annotation.Nullable
    @Override
    public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int id, net.minecraft.world.entity.player.Inventory inventory, net.minecraft.world.entity.player.Player player) {
        return player.isSpectator() ? null : new FabricatorMenu(id, inventory, this);
    }

    /** Where it is, and whether it was opened from afar, for the client's menu: written here, so every way of opening it sends it. */
    @Override
    public void writeClientSideData(net.minecraft.world.inventory.AbstractContainerMenu menu, net.minecraft.network.RegistryFriendlyByteBuf buffer) {
        buffer.writeBlockPos(worldPosition);
        com.voidreclaimer.link.FarMenus.write(menu, buffer);
    }

    net.minecraft.world.inventory.ContainerData menuData() {
        return menuData;
    }

    /** What the screen shows of the job in front, sent every tick while it's open. A done job still here waits for room. */
    private final net.minecraft.world.inventory.ContainerData menuData = new net.minecraft.world.inventory.ContainerData() {
        @Override
        public int get(int index) {
            FabricatorJob head = jobs.isEmpty() ? null : jobs.get(0);
            return switch (index) {
                case FabricatorMenu.PROGRESS -> head == null ? 0 : head.progress();
                case FabricatorMenu.TOTAL -> head == null ? 0 : head.total();
                case FabricatorMenu.WAITING -> head != null && head.isDone() ? 1 : 0;
                case FabricatorMenu.POWERED -> head != null && !head.isDone() && powered ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return FabricatorMenu.DATA;
        }
    };

    /** What it's doing now, in a few words. */
    private Component status() {
        if (jobs.isEmpty()) {
            return Component.translatable("goggles.void_reclaimer.fabricator.idle");
        }
        FabricatorJob head = jobs.get(0);
        if (waitingForRoom()) {
            return Component.translatable("goggles.void_reclaimer.fabricator.waiting", head.result().getHoverName());
        }
        return Component.translatable("goggles.void_reclaimer.fabricator.making", head.result().getHoverName(), Math.round(head.share() * 100f));
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    /** What the goggles and Jade show: the job in front, the queue and what waits to be taken. */
    @Override
    public void addMachineLines(List<Component> lines) {
        ChatFormatting style = jobs.isEmpty() ? ChatFormatting.GRAY : waitingForRoom() ? ChatFormatting.RED : ChatFormatting.GOLD;
        lines.add(status().copy().withStyle(style));
        if (!jobs.isEmpty() && !jobs.get(0).isDone() && powered) {
            MachineGoggles.say(lines, ChatFormatting.AQUA, "fabricator.powered", Config.FABRICATOR_FE_SPEED.get());
        }
        MachineGoggles.say(lines, ChatFormatting.GRAY, "fabricator.queue", jobs.size(), Config.FABRICATOR_QUEUE.get());
        int waiting = itemsToTake();
        if (waiting > 0) {
            MachineGoggles.say(lines, ChatFormatting.GRAY, Fabricator.outputKey(waiting), waiting);
        }
        StorageRefusal.Left kept = keptOut();
        if (kept.says()) {
            lines.add(kept.line().withStyle(ChatFormatting.GOLD));
        }
        int ordered = Math.max(orders.size(), ordersSeen);
        if (ordered > 0) {
            MachineGoggles.say(lines, ChatFormatting.GRAY, "fabricator.orders", ordered);
        }
        // So a player sees why items seem gone before breaking it: a break loses what can't be read.
        int unread = Math.max(unreadHeld(), unreadSeen);
        if (unread > 0) {
            MachineGoggles.say(lines, ChatFormatting.YELLOW, "fabricator.unread", unread);
        }
        MachineGoggles.energy(lines, stored, energyCapacity());
    }

    /**
     * The client gets the queue and the output, which is what its goggles and screen show. Not what can't be read: that stays on the
     * server, which keeps it and brings it back, so the client neither logs it at every update nor puts it into its own output.
     * It gets their count alone, for the goggles line, and how many pattern cells are kept, so its screen shows no recipe either.
     * Nor the saved patterns, readable or not: there may be hundreds, and the ticker sends this about once a second while the block
     * works, so a screen is sent them by its menu, when it opens and when they change.
     */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        tag.remove(UNREAD_OUTPUT);
        tag.remove(STOCK);
        tag.remove(SAVED_PATTERNS);
        tag.remove(OWNER);
        tag.put(JOBS, savedJobs(registries, true));
        CompoundTag laid = new CompoundTag();
        net.minecraft.world.ContainerHelper.saveAllItems(laid, pattern, registries);
        tag.put(PATTERN, laid);
        if (!keptPattern.isEmpty()) {
            tag.putInt(PATTERN_KEPT, keptPattern.size());
        }
        if (unreadHeld() > 0) {
            tag.putInt(UNREAD_HELD, unreadHeld());
        }
        if (!orders.isEmpty()) {
            tag.putInt(ORDERS_HELD, orders.size());
        }
        if (keptOut().says()) {
            tag.putInt(KEPT_SLOT, lastPush == null ? keptSlotSeen : lastPush.slot());
            tag.putString(KEPT_WHY, keptOut().why().id());
        }
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(OUTPUT, output.serializeNBT(registries));
        tag.putInt(ENERGY, stored);
        tag.putString(PAY, pay.getSerializedName());
        tag.putString(OUTPUT_TO, outputTo.getSerializedName());
        if (owner != null) {
            tag.putUUID(OWNER, owner);
        }
        CompoundTag laid = new CompoundTag();
        SavedStacks.saveItems(laid, pattern, keptPattern, registries);
        tag.put(PATTERN, laid);
        tag.put(JOBS, savedJobs(registries, false));
        if (!orders.isEmpty() || !unreadOrders.isEmpty()) {
            tag.put(STOCK, savedOrders());
        }
        if (!savedPatterns.isEmpty() || !unreadSavedPatterns.isEmpty()) {
            tag.put(SAVED_PATTERNS, savedPatternList());
        }
        if (!unreadOutput.isEmpty()) {
            // What a job took and could not be read may be of any kind, like the rest kept unread: written as the lists above are.
            tag.put(UNREAD_OUTPUT, ModCodecs.listOf(unreadOutput.stream().map(Tag::copy).toList()));
        }
    }

    /**
     * The standing orders as saved, with what can't be read after the rest. What can't be read may be of any kind, not only a compound
     * (a string where an order was), which a plain list can't hold beside the orders: {@link ModCodecs#listOf} writes it.
     */
    private Tag savedOrders() {
        List<Tag> saved = new ArrayList<>();
        for (StockOrder order : orders) {
            StockOrder.CODEC.encodeStart(NbtOps.INSTANCE, order)
                    .resultOrPartial(error -> LOGGER.error("A Fabricator stock order at {} can't be saved and is lost: {}", worldPosition, error))
                    .ifPresent(saved::add);
        }
        unreadOrders.forEach(order -> saved.add(order.copy()));
        return ModCodecs.listOf(saved);
    }

    /**
     * The saved patterns as saved, with what can't be read after the rest (written as {@link #savedOrders} is). Only for the disk: a client
     * is not sent them with the block's updates (the screen gets them in its menu), so there is no shorter version for it.
     */
    private Tag savedPatternList() {
        List<Tag> list = new ArrayList<>();
        for (SavedPattern pattern : savedPatterns) {
            SavedPattern.CODEC.encodeStart(NbtOps.INSTANCE, pattern)
                    .resultOrPartial(error -> LOGGER.error("A Fabricator pattern at {} can't be saved and is lost: {}", worldPosition, error))
                    .ifPresent(list::add);
        }
        unreadSavedPatterns.forEach(pattern -> list.add(pattern.copy()));
        return ModCodecs.listOf(list);
    }

    /**
     * The queue as saved, with what can't be read after the rest (written as {@link #savedOrders} is); for the client ({@code shown}),
     * the jobs alone, without it.
     */
    private Tag savedJobs(HolderLookup.Provider registries, boolean shown) {
        // Each job on its own: one that can't be written is lost alone, and said, not the whole queue in silence.
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        List<Tag> saved = new ArrayList<>();
        for (FabricatorJob job : jobs) {
            FabricatorJob.CODEC.encodeStart(ops, shown ? job.withoutUnread() : job)
                    .resultOrPartial(error -> LOGGER.error("A Fabricator job at {} can't be saved and is lost: {}", worldPosition, error))
                    .ifPresent(saved::add);
        }
        if (!shown) {
            unreadJobs.forEach(job -> saved.add(job.copy()));
        }
        return ModCodecs.listOf(saved);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        output.deserializeNBT(registries, tag.getCompound(OUTPUT));
        unreadOutput.clear();
        unreadOutput.addAll(unreadableInOutput(tag.getCompound(OUTPUT), registries));
        // Kept as saved here, of whatever kind; the server's next tick puts what can be read again into the output (bringBackReadable).
        unreadOutput.addAll(ModCodecs.entriesOf(tag.get(UNREAD_OUTPUT)));
        unreadRoom = true;
        unreadSeen = Math.max(0, tag.getInt(UNREAD_HELD));
        ordersSeen = Math.max(0, tag.getInt(ORDERS_HELD));
        keptSlotSeen = tag.contains(KEPT_SLOT) ? tag.getInt(KEPT_SLOT) : -1;
        keptWhySeen = StorageRefusal.byId(tag.getString(KEPT_WHY));
        stored = Math.max(0, tag.getInt(ENERGY));
        pay = PayFrom.byName(tag.getString(PAY));
        outputTo = OutputTo.byName(tag.getString(OUTPUT_TO));
        owner = tag.hasUUID(OWNER) ? tag.getUUID(OWNER) : null;
        java.util.Collections.fill(pattern, ItemStack.EMPTY);
        keptPattern.clear();
        // A cell's place is its meaning: a ghost whose cell is taken is kept, not moved to another cell.
        keptPattern.addAll(SavedStacks.loadItems(tag.getCompound(PATTERN), pattern, registries, "A Fabricator's pattern", false));
        patternKeptSeen = Math.max(0, tag.getInt(PATTERN_KEPT));
        orders.clear();
        unreadOrders.clear();
        ordersRevision++;
        if (tag.contains(STOCK)) {
            Tag raw = tag.get(STOCK);
            DataResult<ModCodecs.Kept<StockOrder>> read = STOCK_CODEC.parse(NbtOps.INSTANCE, raw);
            if (read.result().isPresent()) {
                orders.addAll(read.result().get().read());
                unreadOrders.addAll(read.result().get().unread());
            } else {
                // Not a list at all: kept whole, in a compound so it can sit in the list the rest is saved in (rule 9).
                LOGGER.warn("The standing orders of the Fabricator at {} can't be read and are kept as saved: {}", worldPosition,
                        read.error().map(error -> error.message()).orElse(""));
                CompoundTag whole = new CompoundTag();
                whole.put(UNREAD_STOCK, raw.copy());
                unreadOrders.add(whole);
            }
        }
        savedPatterns.clear();
        unreadSavedPatterns.clear();
        patternsRevision++;
        if (tag.contains(SAVED_PATTERNS)) {
            Tag raw = tag.get(SAVED_PATTERNS);
            DataResult<ModCodecs.Kept<SavedPattern>> read = SAVED_CODEC.parse(NbtOps.INSTANCE, raw);
            if (read.result().isPresent()) {
                // Once each, as saving keeps them: a recipe listed twice (a hand edit) is held at its first place and counts once.
                for (SavedPattern loaded : read.result().get().read()) {
                    if (!hasSavedPattern(loaded.recipe())) {
                        savedPatterns.add(loaded);
                    }
                }
                unreadSavedPatterns.addAll(read.result().get().unread());
            } else {
                // Not a list at all: kept whole, in a compound so it can sit in the list the rest is saved in (rule 9).
                LOGGER.warn("The saved patterns of the Fabricator at {} can't be read and are kept as saved: {}", worldPosition,
                        read.error().map(error -> error.message()).orElse(""));
                CompoundTag whole = new CompoundTag();
                whole.put(UNREAD_SAVED_PATTERNS, raw.copy());
                unreadSavedPatterns.add(whole);
            }
        }
        jobs.clear();
        unreadJobs.clear();
        roomChanged = true;
        if (tag.contains(JOBS)) {
            JOBS_CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get(JOBS)).ifSuccess(read -> {
                jobs.addAll(read.read());
                unreadJobs.addAll(read.unread());
            });
        }
    }

    /**
     * The output's saved stacks that can't be read whole (their mod gone, or a component's), as saved, taken out of the output, where
     * {@link ItemStackHandler} has dropped them or read them stripped of the component.
     */
    private List<Tag> unreadableInOutput(CompoundTag saved, HolderLookup.Provider registries) {
        List<Tag> unread = new ArrayList<>();
        ListTag items = saved.getList("Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < items.size(); i++) {
            CompoundTag item = items.getCompound(i).copy();
            if (readWhole(registries, item).isEmpty()) {
                int slot = item.getInt("Slot");
                if (slot >= 0 && slot < OUTPUT_SLOTS) {
                    output.setStackInSlot(slot, ItemStack.EMPTY);
                }
                item.remove("Slot");
                unread.add(item);
            }
        }
        return unread;
    }

    /** Puts what it keeps unread that can be read again, whole, into the output while there is room; the rest stays as saved. */
    private void bringBackReadable(HolderLookup.Provider registries) {
        boolean back = false;
        for (var it = unreadOutput.iterator(); it.hasNext(); ) {
            ItemStack stack = readWhole(registries, it.next()).orElse(ItemStack.EMPTY);
            if (!stack.isEmpty() && ItemHandlerHelper.insertItemStacked(output, stack.copy(), true).isEmpty()) {
                ItemHandlerHelper.insertItemStacked(output, stack, false);
                it.remove();
                back = true;
            }
        }
        if (back) {
            setChanged();
            tellClients();
        }
    }

    /**
     * A saved item read whole, or empty: one with a part that can't be read, such as a component whose mod has gone, is not read stripped
     * of it, which would lose that part for good; it is kept as saved instead, the one rule {@link ModCodecs#keepingUnread} follows too.
     */
    private static java.util.Optional<ItemStack> readWhole(HolderLookup.Provider registries, Tag item) {
        return SavedStacks.readWhole(registries, item);
    }

    private final class Energy implements net.neoforged.neoforge.energy.IEnergyStorage {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            int accepted = Math.max(0, Math.min(maxReceive, energyCapacity() - stored));
            if (!simulate && accepted > 0) {
                stored += accepted;
                setChanged();
            }
            return accepted;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return stored;
        }

        @Override
        public int getMaxEnergyStored() {
            return energyCapacity();
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }

    /** The output as pipes see it: everything can be taken, nothing put in. */
    private final class TakeOnly implements IItemHandler {
        @Override
        public int getSlots() {
            return OUTPUT_SLOTS;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return output.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return output.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return output.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return false;
        }
    }
}
