package com.voidreclaimer.blueprint;

import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.utility.BlockHelper;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.BlueprintPrintEvent;
import com.voidreclaimer.fabricator.StorageLinks;
import com.voidreclaimer.nanite.SchematicPrint;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.SavedStacks;
import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import javax.annotation.Nullable;
import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * A Blueprint Printer (the owner's answers of 2026-11-15): it holds one deployed schematic, a blueprint or any other Create schematic, and
 * prints it block by block, one every {@code printerTicks}, within {@code printerRange} of itself, paying each block from the storage that
 * touches it ({@link StorageLinks#around}) and {@code printerFePerBlock} Forge Energy. Each cell takes what Create's Schematicannon would take
 * for it, from the bottom up, as the Nanite Swarm prints ({@link SchematicPrint}); a cell it can't pay for is skipped and the first missing
 * item named. A redstone signal or a computer pauses it. It prints in open space only: not aboard a vessel, and not onto one.
 *
 * <p>It walks the cells left in passes: a pass is the cells left in reach when it starts, lowest first; each interval it looks at the next few
 * of them and prints the first it can. A pass that printed nothing says why ({@link Status#MISSING} or {@link Status#BLOCKED}) and the
 * printer looks again {@link #IDLE_TICKS} later, so a big schematic is read once a pass, not every interval.
 */
public class BlueprintPrinterBlockEntity extends BlockEntity
        implements com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, com.voidreclaimer.machine.MachineGoggles.Readout, Clearable,
        com.voidreclaimer.registry.KeepsUnread {
    private static final String SCHEMATIC = "schematic";
    /**
     * In its list of kept schematics only (what its item carries): the key a kept schematic that is not a compound goes under. No saved
     * item stack has it, since a stack's keys are {@code id}, {@code count} and {@code components}.
     */
    private static final String KEPT_TAG = "void_reclaimer:kept_tag";
    private static final String ENERGY = "energy";
    private static final String PAUSED = "paused";
    private static final String PRINTED = "printed";
    /** In the update tag only: it keeps a schematic it can't read, which the client is never sent. */
    private static final String SCHEMATIC_KEPT = "schematic_kept";
    /** Ticks a printer with nothing it can print waits before it reads its schematic again. */
    static final int IDLE_TICKS = 40;
    /** Cells it looks at in one interval at most, printing the first it can. */
    static final int CHECKS = 64;

    /** What the printer is doing: a fixed set, the printer's own states, read by the goggles and computers. */
    public enum Status {
        /** It holds no schematic. */
        EMPTY,
        /** It holds a schematic that can't be read (a missing mod's part): kept as saved, and it takes no other. */
        UNREADABLE,
        /** What it holds is not a deployed schematic. */
        NOT_DEPLOYED,
        /** The schematic's file can't be found or read. */
        NO_FILE,
        /** It is aboard a vessel, or the schematic is deployed in one: it prints in open space only. */
        ON_A_VESSEL,
        /** A redstone signal or a computer pauses it. */
        PAUSED,
        /** Less Forge Energy than one block costs. */
        NO_POWER,
        /** Cells are left in reach, but the storage has nothing that pays for them. */
        MISSING,
        /** Cells are left in reach, but none can be printed now (something stands there, or a mod refused). */
        BLOCKED,
        /** Cells are left, none in reach. */
        FAR,
        PRINTING,
        /** Every cell is filled. */
        DONE;

        /** The name a computer reads, as {@code no_power}. */
        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private final IEnergyStorage energy = new Energy();
    private final Slot slot = new Slot();
    private ItemStack schematic = ItemStack.EMPTY;
    /** The saved schematic, when it can't be read: written back as it was, and the printer takes no other until it can (extensibility rule 9). */
    @Nullable
    private Tag kept;
    /** The client's copy of "it keeps one": the kept schematic itself stays on the server. */
    private boolean keptSeen;
    private int stored;
    private boolean paused;
    private int printed;

    // The pass, not saved: a loaded printer starts a new one.
    private Status status = Status.EMPTY;
    private ItemStack missing = ItemStack.EMPTY;
    private int left;
    private List<BlockPos> queue = List.of();
    private int cursor;
    private boolean passPrinted;
    private ItemStack passMissing = ItemStack.EMPTY;
    private long idleUntil;
    private Status idleStatus = Status.EMPTY;
    /** What the client was last sent, so an unchanged printer sends nothing. */
    private int sent = -1;

    public BlueprintPrinterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BLUEPRINT_PRINTER.get(), pos, state);
    }

    /** Forge Energy input; nothing can be taken out. */
    public IEnergyStorage energy() {
        return energy;
    }

    public int storedEnergy() {
        return stored;
    }

    public int energyCapacity() {
        return Config.PRINTER_FE_BUFFER.get();
    }

    /** Forge Energy each block costs. */
    public int energyPerBlock() {
        return Config.PRINTER_FE_PER_BLOCK.get();
    }

    public double range() {
        return Config.PRINTER_RANGE.get();
    }

    public Status status() {
        return status;
    }

    /** The first item a pass found missing, or empty. */
    public ItemStack missing() {
        return missing;
    }

    /** Cells left to fill, in reach or not, as of the last pass; a cell in a chunk that is not loaded counts as left. */
    public int left() {
        return left;
    }

    /** Blocks this printer has printed. */
    public int printed() {
        return printed;
    }

    public boolean paused() {
        return paused;
    }

    /** Pauses it, or lets it go on (a computer's {@code setPaused}); a redstone signal pauses it as well. */
    public void setPaused(boolean pause) {
        if (paused != pause) {
            paused = pause;
            setChanged();
        }
    }

    /** The schematic it holds, or empty. */
    public ItemStack schematic() {
        return schematic;
    }

    /** Whether it keeps a schematic that can't be read, and so takes no other. Either side. */
    public boolean keepsUnread() {
        return kept != null || keptSeen;
    }

    /**
     * Puts in {@code stack}, one deployed schematic, and gives back the one it held (or empty); null, taking nothing, when it keeps one that
     * can't be read or {@code stack} is not a deployed schematic.
     */
    @Nullable
    public ItemStack insert(ItemStack stack) {
        if (kept != null || !SchematicPrint.isDeployed(stack)) {
            return null;
        }
        ItemStack was = schematic;
        schematic = stack.copyWithCount(1);
        restart();
        return was;
    }

    /** Takes out the schematic it holds, or empty. */
    public ItemStack take() {
        ItemStack was = schematic;
        schematic = ItemStack.EMPTY;
        restart();
        return was;
    }

    /**
     * The one slot as an item handler, for tests and tools. It is not a capability: no hopper or funnel reaches it, a schematic goes in by
     * hand (a default taken alone, Running page row n1115b-printer-controls).
     */
    public net.neoforged.neoforge.items.IItemHandlerModifiable slot() {
        return slot;
    }

    /** Forgets the pass: a new schematic, or none, starts afresh. */
    private void restart() {
        queue = List.of();
        cursor = 0;
        passPrinted = false;
        passMissing = ItemStack.EMPTY;
        missing = ItemStack.EMPTY;
        left = 0;
        idleUntil = 0;
        status = schematic.isEmpty() ? Status.EMPTY : Status.PRINTING;
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Empties it without dropping anything. Sable calls this on the old block once it has copied it into a ship, or out of one, and then
     * removes the block: without it, the schematic would drop as well as come along.
     */
    @Override
    public void clearContent() {
        schematic = ItemStack.EMPTY;
        kept = null;
        keptSeen = false;
    }

    /**
     * What a break drops: the schematic, and one kept as saved if it can be read now. One that can't be read stays kept, so the printer's
     * own item takes it ({@link #collectImplicitComponents}, L134): a player's break drops this before the loot is rolled.
     */
    List<ItemStack> drops() {
        List<ItemStack> out = new ArrayList<>();
        if (!schematic.isEmpty()) {
            out.add(schematic.copy());
        }
        if (kept != null && level != null) {
            var read = SavedStacks.readWhole(level.registryAccess(), kept);
            if (read.isPresent()) {
                out.add(read.get());
            } else {
                VoidReclaimer.LOGGER.warn("A Blueprint Printer at {} broke keeping a schematic it can't read (a missing mod?): its own item carries it if it drops;"
                        + " if nothing drops (a creative break, salvage, an explosion that destroys the item), it is lost", worldPosition.toShortString());
            }
        }
        return out;
    }

    /** A kept schematic that can't be read goes with the printer's item, whole (L134); one that can be read drops with the break. */
    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        // A printer set down already holding or keeping one left its item's carried schematic unread, among its components: it goes on
        // with this one, not under it (SavedStacks.carryUnread).
        SavedStacks.carryUnread(components, this, components(), level == null ? null : level.registryAccess());
    }

    /** Set down from the item of a broken printer, it keeps again the schematic that printer could not read (L134). */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        if (kept == null && schematic.isEmpty()) {
            SavedStacks.keepCarried(input.get(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get()), this);
        }
    }

    /**
     * Its one list: the schematic it kept as saved because it can't read it, at most one. Set from an item carrying more, it keeps the
     * first and the rest are lost, as before the helper. A kept schematic that is not a compound (a save hand-edited, or written by another
     * version) is an entry of its own, the tag under {@link #KEPT_TAG}, so its item carries that too (it was lost, 2026-11-30).
     */
    @Override
    public List<KeptList> keptLists() {
        return List.of(new KeptList(SCHEMATIC, BlueprintPrinterBlockEntity::unwrapped, () -> kept == null ? List.of() : List.of(wrapped(kept)), carried -> {
            if (!carried.isEmpty()) {
                kept = unwrapped(carried.get(0)).copy();
                if (carried.size() > 1) {
                    com.voidreclaimer.VoidReclaimer.LOGGER.warn("A Blueprint Printer at {} was set down from an item carrying {} schematics it can't read: it keeps the first, and the rest are lost",
                            worldPosition.toShortString(), carried.size());
                }
            }
        }));
    }

    /** A kept schematic as an entry of its list: a compound is its own entry, any other tag goes in one under {@link #KEPT_TAG}. */
    private static CompoundTag wrapped(Tag saved) {
        if (saved instanceof CompoundTag entry) {
            return entry;
        }
        CompoundTag entry = new CompoundTag();
        entry.put(KEPT_TAG, saved);
        return entry;
    }

    /** The kept schematic in an entry of its list: the tag under {@link #KEPT_TAG} when that is all it holds, else the entry itself. */
    private static Tag unwrapped(CompoundTag entry) {
        return entry.size() == 1 && entry.contains(KEPT_TAG) ? entry.get(KEPT_TAG) : entry;
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, BlueprintPrinterBlockEntity printer) {
        if (level.getGameTime() % Config.PRINTER_TICKS.get() == 0) {
            printer.status = printer.step((ServerLevel) level);
        }
        int shown = Objects.hash(printer.status, printer.stored / 100, printer.printed, printer.left, printer.missing.getItem(), printer.paused);
        if (shown != printer.sent) {
            printer.sent = shown;
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    /** One interval: prints at most one block, and says what it is doing. */
    private Status step(ServerLevel level) {
        if (kept != null) {
            return Status.UNREADABLE;
        }
        if (schematic.isEmpty()) {
            return Status.EMPTY;
        }
        if (!SchematicPrint.isDeployed(schematic)) {
            return Status.NOT_DEPLOYED;
        }
        if (Ships.inPlots(level, worldPosition)) {
            return Status.ON_A_VESSEL; // printing onto a ship, or from one, comes later (the owner's answers)
        }
        SchematicLevel plan = SchematicPrint.plan(level, schematic);
        if (plan == null) {
            return Status.NO_FILE;
        }
        if (Ships.inPlots(level, plan.anchor)) {
            return Status.ON_A_VESSEL;
        }
        if (paused || level.hasNeighborSignal(worldPosition)) {
            return Status.PAUSED;
        }
        if (cursor >= queue.size()) {
            if (!queue.isEmpty() && !passPrinted) {
                // A whole pass printed nothing: say why, and look again a little later.
                missing = passMissing;
                idleStatus = passMissing.isEmpty() ? Status.BLOCKED : Status.MISSING;
                idleUntil = level.getGameTime() + IDLE_TICKS;
                queue = List.of();
                return idleStatus;
            }
            if (level.getGameTime() < idleUntil) {
                return idleStatus;
            }
            scan(level, plan);
            if (queue.isEmpty()) {
                idleStatus = left == 0 ? Status.DONE : Status.FAR;
                idleUntil = level.getGameTime() + IDLE_TICKS;
                return idleStatus;
            }
        }
        // Power is looked at only once there is a cell to print, so a printer that is done, or has nothing in reach, says so with none.
        int cost = energyPerBlock();
        if (stored < cost) {
            return Status.NO_POWER;
        }
        List<Held> stores = held(StorageLinks.around(level, worldPosition));
        for (int checks = 0; checks < CHECKS && cursor < queue.size(); checks++) {
            BlockPos at = queue.get(cursor++);
            if (level.hasChunkAt(at) && printOne(level, plan, at, stores, cost)) {
                return Status.PRINTING;
            }
        }
        return passPrinted ? Status.PRINTING : passMissing.isEmpty() ? Status.BLOCKED : Status.MISSING;
    }

    /** Reads the schematic for a new pass: the cells left, and those in reach, lowest first. */
    private void scan(ServerLevel level, SchematicLevel plan) {
        List<BlockPos> all = SchematicPrint.left(level, plan);
        double reach = range() * range();
        Vec3 centre = worldPosition.getCenter();
        left = all.size() + SchematicPrint.unloaded(level, plan); // a cell in a chunk not loaded counts, so it can't read done early
        queue = all.stream().filter(at -> at.getCenter().distanceToSqr(centre) <= reach).toList();
        cursor = 0;
        passPrinted = false;
        passMissing = ItemStack.EMPTY;
    }

    /** Prints the cell at {@code at} when it is still free and it can pay for it; whether it did. */
    private boolean printOne(ServerLevel level, SchematicLevel plan, BlockPos at, List<Held> stores, int cost) {
        BlockState want = com.voidreclaimer.blockwear.BlockWear.whole(plan.getBlockState(at)); // a print is new
        BlockState now = level.getBlockState(at);
        if (now == want || !now.canBeReplaced()) {
            return false; // filled since the pass began
        }
        BlockEntity planned = plan.getBlockEntity(at);
        ItemRequirement needs = ItemRequirement.of(want, planned);
        if (needs.isInvalid()) {
            return false; // Create can't print it either: a block with no item
        }
        List<Take> takes = new ArrayList<>();
        ItemStack lacking = reserve(stores, needs, takes);
        if (!lacking.isEmpty()) {
            if (passMissing.isEmpty()) {
                passMissing = lacking;
                if (missing.isEmpty()) {
                    missing = lacking;
                }
            }
            return false;
        }
        if (!level.isUnobstructed(want, at, CollisionContext.empty())) {
            return false;
        }
        if (NeoForge.EVENT_BUS.post(new BlueprintPrintEvent(level, at, want, worldPosition, null)).isCanceled()) {
            return false;
        }
        BlockSnapshot snapshot = BlockSnapshot.create(level.dimension(), level, at);
        ItemStack used = takes.isEmpty() ? ItemStack.EMPTY : takes.get(0).handler().getStackInSlot(takes.get(0).slot()).copyWithCount(1);
        BlockHelper.placeSchematicBlock(level, want, at, used, BlockHelper.prepareBlockEntityData(level, want, planned));
        if (EventHooks.onBlockPlace(null, snapshot, Direction.UP)) {
            com.voidreclaimer.nanite.SchematicPrint.undo(level, at, snapshot);
            return false;
        }
        if (level.getBlockState(at) == now) {
            return false;
        }
        com.voidreclaimer.registry.SavedStacks.namePrinted(level, at, used);
        takes.forEach(take -> take.pay(level, worldPosition));
        stored -= cost;
        printed++;
        left = Math.max(0, left - 1);
        passPrinted = true;
        missing = ItemStack.EMPTY;
        setChanged();
        return true;
    }

    /** A slot of the storage beside it that holds something. */
    private record Held(IItemHandler handler, int slot) {}

    /**
     * The slots of {@code handlers} that hold something, at most {@code fabricator.storageSlots} looked at, as a Fabricator looks: read once an
     * interval, so a big vault is not read again for each cell.
     */
    private static List<Held> held(List<IItemHandler> handlers) {
        List<Held> out = new ArrayList<>();
        int budget = Config.FABRICATOR_STORAGE_SLOTS.get();
        for (IItemHandler handler : handlers) {
            for (int slot = 0; slot < handler.getSlots() && budget > 0; slot++, budget--) {
                if (!handler.getStackInSlot(slot).isEmpty()) {
                    out.add(new Held(handler, slot));
                }
            }
        }
        return out;
    }

    /** Where one requirement is paid from: {@code count} of what is in {@code slot} of {@code handler}, or one use of a tool there. */
    private record Take(IItemHandler handler, int slot, int count, boolean damage) {
        void pay(ServerLevel level, BlockPos printer) {
            if (!damage) {
                handler.extractItem(slot, count, false);
                return;
            }
            ItemStack tool = handler.extractItem(slot, 1, false);
            tool.hurtAndBreak(1, level, (LivingEntity) null, item -> {});
            if (!tool.isEmpty()) {
                ItemStack rest = handler.insertItem(slot, tool, false);
                rest = rest.isEmpty() ? rest : ItemHandlerHelper.insertItemStacked(handler, rest, false);
                if (!rest.isEmpty()) {
                    Block.popResource(level, printer.above(), rest);
                }
            }
        }
    }

    /**
     * Finds in {@code stores} what pays for {@code needs}, into {@code takes}, without taking it; returns empty when it all can be paid, or else
     * the first requirement's item it could not find.
     */
    private static ItemStack reserve(List<Held> stores, ItemRequirement needs, List<Take> takes) {
        for (ItemRequirement.StackRequirement one : needs.getRequiredItems()) {
            boolean damage = one.usage == ItemRequirement.ItemUseType.DAMAGE;
            int count = damage ? 1 : one.stack.getCount();
            Take found = null;
            for (Held held : stores) {
                IItemHandler handler = held.handler();
                int slot = held.slot();
                ItemStack there = handler.getStackInSlot(slot);
                int want = reserved(takes, handler, slot) + count;
                // Never an item that carries what a placed block would lose: the print places the block without its components (L134).
                if (!there.isEmpty() && SavedStacks.pays(one, there) && there.getCount() >= want
                        && handler.extractItem(slot, want, true).getCount() >= want) {
                    found = new Take(handler, slot, count, damage);
                    break;
                }
            }
            if (found == null) {
                return one.stack.copyWithCount(Math.max(1, count));
            }
            takes.add(found);
        }
        return ItemStack.EMPTY;
    }

    /**
     * What a print of {@code needs} would take from {@code handlers}: a copy of each stack as it would be taken, without taking it; null
     * when it can't all be paid. For tests.
     */
    @Nullable
    public static List<ItemStack> wouldTake(List<IItemHandler> handlers, ItemRequirement needs) {
        List<Take> takes = new ArrayList<>();
        if (!reserve(held(handlers), needs, takes).isEmpty()) {
            return null;
        }
        return takes.stream().map(take -> take.handler().getStackInSlot(take.slot()).copyWithCount(take.count())).toList();
    }

    private static int reserved(List<Take> takes, IItemHandler handler, int slot) {
        int sum = 0;
        for (Take take : takes) {
            if (take.handler() == handler && take.slot() == slot) {
                sum += take.count();
            }
        }
        return sum;
    }

    /** The status in words, with what it needs. */
    public Component statusLine() {
        String key = "status.void_reclaimer.blueprint_printer." + status.id();
        return switch (status) {
            case PRINTING -> printingLine(left);
            case MISSING -> Component.translatable(key, missing.isEmpty() ? Component.literal("?") : missing.getHoverName());
            case FAR -> Component.translatable(key, (long) range());
            case NO_POWER -> Component.translatable(key, energyPerBlock());
            default -> Component.translatable(key);
        };
    }

    /** What a right-click says. */
    public Component readout() {
        return readoutLine(statusLine(), stored, energyCapacity(), printed).withStyle(ChatFormatting.AQUA);
    }

    /** The status line while it prints: how many blocks are left. */
    static MutableComponent printingLine(int left) {
        return Component.translatable(oneKey("status.void_reclaimer.blueprint_printer.printing", left), left);
    }

    /** The right-click line: the status, the energy and how many blocks it has printed. */
    static MutableComponent readoutLine(Component status, int stored, int capacity, int printed) {
        return Component.translatable(oneKey("message.void_reclaimer.blueprint_printer.state", printed), status, stored, capacity, printed);
    }

    /** The goggles' line for the blocks it has printed. */
    static MutableComponent printedLine(int printed) {
        return Component.translatable(oneKey("goggles.void_reclaimer.blueprint_printer.printed", printed), printed);
    }

    /**
     * The line for a count of blocks ({@code key} for any other count, {@code key_one} for one) so it reads "1 block left", not "1 blocks
     * left". Both lines take the same arguments, the singular one by position.
     */
    static String oneKey(String key, int blocks) {
        return blocks == 1 ? key + "_one" : key;
    }

    /** Create's goggles: power, status and blocks printed, in the lines {@link #goggleLines} gives. */
    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        for (Component line : goggleLines()) {
            tooltip.add(Component.literal("    ").append(line));
        }
        return true;
    }

    /** The goggle lines without their title, for Jade, which has the block's name already. */
    @Override
    public void addMachineLines(List<Component> lines) {
        List<Component> all = goggleLines();
        lines.addAll(all.subList(1, all.size()));
    }

    /** The goggle lines: a title, then power, status and blocks printed. */
    public List<Component> goggleLines() {
        boolean working = status == Status.PRINTING || status == Status.DONE;
        return List.of(
                Component.translatable("block.void_reclaimer.blueprint_printer"),
                com.voidreclaimer.energy.EnergyLine.goggles(stored, energyCapacity()),
                statusLine().copy().withStyle(working ? ChatFormatting.AQUA : ChatFormatting.GOLD),
                printedLine(printed).withStyle(ChatFormatting.GRAY));
    }

    /**
     * The client gets what the goggles show. Not a schematic it keeps as saved: the client could not read it either, and would log it at
     * every update; it is told only that one is kept.
     */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        if (kept != null) {
            tag.remove(SCHEMATIC);
            tag.putBoolean(SCHEMATIC_KEPT, true);
        }
        tag.putString("status", status.name());
        tag.putInt("left", left);
        if (!missing.isEmpty()) {
            tag.putString("missing", BuiltInRegistries.ITEM.getKey(missing.getItem()).toString());
        }
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (kept != null) {
            tag.put(SCHEMATIC, kept.copy());
        } else if (!schematic.isEmpty()) {
            tag.put(SCHEMATIC, schematic.save(registries));
        }
        tag.putInt(ENERGY, stored);
        tag.putBoolean(PAUSED, paused);
        tag.putInt(PRINTED, printed);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        schematic = ItemStack.EMPTY;
        kept = null;
        keptSeen = tag.getBoolean(SCHEMATIC_KEPT);
        if (tag.contains(SCHEMATIC)) {
            Tag saved = tag.get(SCHEMATIC);
            var read = SavedStacks.readWhole(registries, saved);
            if (read.isPresent()) {
                schematic = read.get();
            } else {
                kept = saved.copy();
                VoidReclaimer.LOGGER.warn("A Blueprint Printer at {} keeps a schematic it can't read (a missing mod?)", worldPosition.toShortString());
            }
        }
        stored = Math.max(0, tag.getInt(ENERGY));
        paused = tag.getBoolean(PAUSED);
        printed = Math.max(0, tag.getInt(PRINTED));
        // Only the client is sent these (getUpdateTag); a save has none, and the printer finds them again at its next pass.
        if (tag.contains("status")) {
            try {
                status = Status.valueOf(tag.getString("status"));
            } catch (IllegalArgumentException unknown) {
                status = Status.EMPTY;
            }
            left = tag.getInt("left");
            ResourceLocation item = ResourceLocation.tryParse(tag.getString("missing"));
            missing = item == null || !tag.contains("missing") ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(item));
        }
    }

    private final class Slot implements net.neoforged.neoforge.items.IItemHandlerModifiable {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int index) {
            return schematic;
        }

        @Override
        public void setStackInSlot(int index, ItemStack stack) {
            schematic = stack.copy();
            restart();
        }

        @Override
        public ItemStack insertItem(int index, ItemStack stack, boolean simulate) {
            if (!schematic.isEmpty() || !isItemValid(index, stack)) {
                return stack;
            }
            if (!simulate) {
                insert(stack);
            }
            return stack.copyWithCount(stack.getCount() - 1);
        }

        @Override
        public ItemStack extractItem(int index, int amount, boolean simulate) {
            if (amount <= 0 || schematic.isEmpty()) {
                return ItemStack.EMPTY;
            }
            return simulate ? schematic.copy() : take();
        }

        @Override
        public int getSlotLimit(int index) {
            return 1;
        }

        @Override
        public boolean isItemValid(int index, ItemStack stack) {
            return kept == null && SchematicPrint.isDeployed(stack);
        }
    }

    private final class Energy implements IEnergyStorage {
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
}
