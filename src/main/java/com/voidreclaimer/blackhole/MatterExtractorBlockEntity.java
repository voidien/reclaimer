package com.voidreclaimer.blackhole;

import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * The Matter Extractor (black holes Phase 6 PR 5): the controller of a 3 x 3 x 3 casing ({@link ExtractorCasing}), formed by a sneak-use
 * with an empty hand ({@link ExtractorAssembly}), with a Forge Energy buffer of {@code blackHoles.extractorEnergyBuffer} that takes from
 * any side. Once a second its tick puts it in its level's pass ({@link MatterExtractors}), which reads where its vessel stands round a
 * black hole, the share of its kind's yield it earns ({@link #reading}) and draws the power it used. What it earns comes out here: its
 * kind's loot table rolled into a {@value #OUTPUT_SLOTS}-slot output that pipes and hoppers take from (nothing goes in), and its dust into
 * a store of its own that a Fabricator draws from ({@link com.voidreclaimer.api.dust.DustSources#BLOCK}), each kind up to a Dust Tank's
 * most. What a roll makes that has no room waits in it, and goes out first; while anything waits, or its dust store holds the most of
 * every dust its yield gives, it is full and pauses ({@link ExtractorReading.Why#FULL}). Broken, its items drop and its dust spills.
 */
public class MatterExtractorBlockEntity extends BlockEntity implements com.voidreclaimer.machine.HoldsItems,
        com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, com.voidreclaimer.machine.MachineGoggles.Readout,
        net.minecraft.world.MenuProvider, com.voidreclaimer.registry.KeepsUnread {
    private static final String FORMED = "formed";
    private static final String ENERGY = "energy";
    private static final String OUTPUT = "output";
    private static final String WAITING = "waiting";
    private static final String DUST = "dust";
    private static final String CARRIED = "carried_rolls";
    /** In the client's update tag only, never saved: what its last pass read, and how many items wait. */
    private static final String READING = "reading";
    private static final String WAITING_SHOWN = "waiting_shown";
    /** Slots in its output. */
    public static final int OUTPUT_SLOTS = 9;
    /** Ticks between a formed extractor's looks at its casing. */
    static final int CHECK_TICKS = 20;

    private final IEnergyStorage energy = new Energy();
    private final ItemStackHandler output = new ItemStackHandler(OUTPUT_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final IItemHandler items = new Out();
    private final com.voidreclaimer.api.dust.DustSource dustSource = new Source();
    /** What a roll made that had no room in the output: it goes out first, and while anything waits the extractor is full. */
    private final java.util.List<net.minecraft.world.item.ItemStack> waiting = new java.util.ArrayList<>();
    /**
     * The saved stacks of its output, and of what waits, that it can't read whole (a gone mod's item or component), kept as saved and
     * written back after the rest (extensibility rule 9; known issue extractor-output-unread): a black hole kind's loot table may give
     * another mod's items.
     */
    private java.util.List<CompoundTag> keptOutput = java.util.List.of();
    private java.util.List<CompoundTag> keptWaiting = java.util.List.of();
    private com.voidreclaimer.dust.DustData dust = com.voidreclaimer.dust.DustData.EMPTY;
    /** The part of a roll its passes have earned and not yet rolled, under 1. */
    private double carriedRolls;
    private boolean formed;
    private long stored;
    /** What the last pass read; not saved, so none until the first pass after a load. */
    private ExtractorReading reading = ExtractorReading.NONE;
    /** What was last sent to the client for its goggles and Jade lines ({@link #sendIfShownChanged}); server only. */
    private int sent;
    /** On the client: how many items wait in it, as the server last sent. */
    private int waitingShown;

    public MatterExtractorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MATTER_EXTRACTOR.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MatterExtractorBlockEntity extractor) {
        if (level.getGameTime() % CHECK_TICKS != 0) {
            return;
        }
        if (extractor.formed) {
            ExtractorAssembly.check(extractor);
        }
        // What waits goes out as soon as a pipe or a hand makes room, working or not.
        extractor.flushWaiting();
        if (level instanceof ServerLevel server) {
            MatterExtractors.due(server, extractor);
            // The last pass's reading (set at the end of the last second's tick), its power and its dust, for goggles and Jade.
            extractor.sendIfShownChanged();
        }
    }

    /** Forge Energy in, from any side, up to the buffer; none out. */
    public IEnergyStorage energy() {
        return energy;
    }

    /** Whether its casing is formed round it. */
    public boolean formed() {
        return formed;
    }

    void setFormed(boolean formed) {
        if (this.formed == formed) {
            return;
        }
        this.formed = formed;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** The way it faces: its casing stands in front of it, along this. */
    public Direction facing() {
        return getBlockState().getValue(MatterExtractorBlock.FACING);
    }

    /** Forge Energy it holds. */
    public long stored() {
        return stored;
    }

    /** What its last pass read: {@link ExtractorReading#NONE} before the first. */
    public ExtractorReading reading() {
        return reading;
    }

    void setReading(ExtractorReading reading) {
        this.reading = reading;
    }

    /** Spends {@code fe} of what it holds, as a pass that worked used it. */
    void draw(long fe) {
        if (fe <= 0L) {
            return;
        }
        stored = Math.max(0L, stored - fe);
        setChanged();
    }

    /** Its output for pipes and hoppers: items come out, nothing goes in. */
    public IItemHandler items() {
        return items;
    }

    /** The raw output, for tests and drops. */
    @Override
    public ItemStackHandler inventory() {
        return output;
    }

    /** What waits for room in its output, as copies. */
    public java.util.List<net.minecraft.world.item.ItemStack> waiting() {
        return waiting.stream().map(net.minecraft.world.item.ItemStack::copy).toList();
    }

    /** Its dust store, for a Fabricator. */
    public com.voidreclaimer.api.dust.DustSource dustSource() {
        return dustSource;
    }

    /** The dust it holds. */
    public com.voidreclaimer.dust.DustData dust() {
        return dust;
    }

    /** The most of each dust kind its store holds: a Dust Tank's ({@code dust.tankCapacity}). */
    public static float dustCapacity() {
        return com.voidreclaimer.dust.DustTankBlockEntity.capacity();
    }

    /** The part of a roll earned and not yet rolled. */
    public double carriedRolls() {
        return carriedRolls;
    }

    /**
     * Whether it is full for a pass that would earn {@code yield}: what waits is moved into the output first, and it is full while anything
     * still waits, or while its dust store holds the most of every dust kind {@code yield} gives (a yield of loot alone is never full of dust).
     */
    boolean full(com.voidreclaimer.api.blackhole.ExtractorYield yield) {
        if (!flushWaiting()) {
            return true;
        }
        float most = dustCapacity();
        java.util.List<net.minecraft.resources.ResourceLocation> gives = yield.dustPerMinute().entrySet().stream()
                .filter(entry -> entry.getValue() > 0f).map(java.util.Map.Entry::getKey).toList();
        return !gives.isEmpty() && gives.stream().allMatch(kind -> dust.get(kind) >= most);
    }

    /** Moves what waits into the output as far as there is room; whether nothing waits now. */
    boolean flushWaiting() {
        if (waiting.isEmpty()) {
            return true;
        }
        java.util.List<net.minecraft.world.item.ItemStack> left = new java.util.ArrayList<>();
        for (net.minecraft.world.item.ItemStack stack : waiting) {
            // The handler keeps the very stack it is given when it fits an empty slot: a copy goes in.
            net.minecraft.world.item.ItemStack rest = ItemHandlerHelper.insertItemStacked(output, stack.copy(), false);
            if (!rest.isEmpty()) {
                left.add(rest);
            }
        }
        boolean same = left.size() == waiting.size();
        for (int i = 0; same && i < left.size(); i++) {
            same = net.minecraft.world.item.ItemStack.matches(left.get(i), waiting.get(i));
        }
        if (!same) {
            waiting.clear();
            waiting.addAll(left);
            setChanged();
        }
        return waiting.isEmpty();
    }

    /**
     * Takes in what a pass earned: {@code rolls} rolls of {@code table} into the output (what has no room waits), {@code earned} dust into
     * its store, each kind up to the most it holds, and {@code carried} kept for the next pass.
     */
    void earn(ServerLevel level, java.util.List<net.minecraft.world.item.ItemStack> made, java.util.Map<net.minecraft.resources.ResourceLocation, Float> earned,
              double carried) {
        for (net.minecraft.world.item.ItemStack stack : made) {
            if (stack.isEmpty()) {
                continue;
            }
            net.minecraft.world.item.ItemStack rest = ItemHandlerHelper.insertItemStacked(output, stack.copy(), false);
            if (!rest.isEmpty()) {
                waiting.add(rest);
            }
        }
        if (!earned.isEmpty()) {
            setDust(com.voidreclaimer.dust.DustTransfer.plus(dust, earned, dustCapacity()));
        }
        carriedRolls = Double.isFinite(carried) && carried > 0.0 ? carried : 0.0;
        setChanged();
    }

    private void setDust(com.voidreclaimer.dust.DustData now) {
        if (now.equals(dust)) {
            return;
        }
        dust = now;
        setChanged();
    }

    /**
     * Broken: its dust spills where it stood, as a Dust Tank's does ({@link com.voidreclaimer.dust.DustSpills#spill}), aboard a ship at
     * its place in the world; in the plot of a ship that is gone, nothing spills. What waits drops with the output's items.
     */
    void spill(ServerLevel level) {
        for (net.minecraft.world.item.ItemStack stack : waiting) {
            net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, stack.copy());
        }
        waiting.clear();
        if (dust.amounts().isEmpty()) {
            return;
        }
        net.minecraft.world.phys.Vec3 at = com.voidreclaimer.ship.Ships.worldCentre(level, worldPosition);
        if (at == null && com.voidreclaimer.ship.Ships.inPlots(level, worldPosition)) {
            return;
        }
        com.voidreclaimer.dust.DustData out = dust;
        dust = com.voidreclaimer.dust.DustData.EMPTY;
        setChanged();
        com.voidreclaimer.dust.DustSpills.spill(level, worldPosition, at != null ? at : net.minecraft.world.phys.Vec3.atCenterOf(worldPosition), out);
    }

    @Override
    public net.minecraft.network.chat.Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    /** Its screen ({@link MatterExtractorMenu}): none for a spectator, who hears vanilla's "can't open". */
    @javax.annotation.Nullable
    @Override
    public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int id, net.minecraft.world.entity.player.Inventory inventory,
            net.minecraft.world.entity.player.Player player) {
        return player.isSpectator() ? null : new MatterExtractorMenu(id, inventory, this);
    }

    /** Where it is, for the client's menu: written here, so every way of opening it sends it. */
    @Override
    public void writeClientSideData(net.minecraft.world.inventory.AbstractContainerMenu menu, net.minecraft.network.RegistryFriendlyByteBuf buffer) {
        buffer.writeBlockPos(worldPosition);
    }

    /** Emptied without a drop or a spill, what it kept as saved too: copied into a ship by Sable (the copy has it all), or replaced by {@code /setblock}. */
    @Override
    public void clearContent() {
        emptied();
        keptOutput = java.util.List.of();
        keptWaiting = java.util.List.of();
    }

    /**
     * Emptied once its items have dropped and its dust spilled, as it breaks: what it kept as saved and can't read stays, for its item to
     * carry ({@link #collectImplicitComponents}), as the loot table reads the block after this.
     */
    void emptied() {
        emptySlots();
        waiting.clear();
        dust = com.voidreclaimer.dust.DustData.EMPTY;
        carriedRolls = 0.0;
        setChanged();
    }

    /** As it breaks: drops what it kept as saved that can be read now (its mod back, or carried in by an item); the rest stays for its item. */
    void dropKept(net.minecraft.world.level.Level level) {
        keptOutput = com.voidreclaimer.registry.SavedStacks.dropKept(level, worldPosition, keptOutput, entry -> entry, "A Matter Extractor");
        keptWaiting = com.voidreclaimer.registry.SavedStacks.dropKept(level, worldPosition, keptWaiting, entry -> entry, "A Matter Extractor");
    }

    /** Its two lists: its output's entries (slot and stack, as the output saves them) and what waits (the stack alone), under their saved keys. */
    @Override
    public java.util.List<com.voidreclaimer.registry.KeepsUnread.KeptList> keptLists() {
        return java.util.List.of(
                new com.voidreclaimer.registry.KeepsUnread.KeptList(OUTPUT, entry -> entry, () -> keptOutput, list -> keptOutput = list),
                new com.voidreclaimer.registry.KeepsUnread.KeptList(WAITING, entry -> entry, () -> keptWaiting, list -> keptWaiting = list));
    }

    /** What it kept and can't read goes with its item, whole (L134); what can be read drops as its output does. */
    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        com.voidreclaimer.registry.SavedStacks.carryUnread(components, this, components(), level == null ? null : level.registryAccess());
    }

    /** Set down from the item of a broken extractor, it keeps again what that one could not read (L134). */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        com.voidreclaimer.registry.SavedStacks.keepCarried(input.get(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get()), this);
    }

    /** The most it holds. */
    public long capacity() {
        return Config.BLACK_HOLE_EXTRACTOR_BUFFER.get();
    }

    private static int clamp(long fe) {
        return (int) Math.max(0L, Math.min(Integer.MAX_VALUE, fe));
    }


    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean(FORMED, formed);
        tag.putLong(ENERGY, stored);
        // The output as its handler saves it, then what it kept as saved; what waits, then what it kept of that.
        CompoundTag out = output.serializeNBT(registries);
        if (!keptOutput.isEmpty()) {
            net.minecraft.nbt.ListTag list = out.getList(com.voidreclaimer.registry.SavedStacks.ITEMS, net.minecraft.nbt.Tag.TAG_COMPOUND);
            keptOutput.forEach(entry -> list.add(entry.copy()));
            out.put(com.voidreclaimer.registry.SavedStacks.ITEMS, list);
        }
        tag.put(OUTPUT, out);
        if (!waiting.isEmpty() || !keptWaiting.isEmpty()) {
            net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
            waiting.forEach(stack -> list.add(stack.save(registries)));
            keptWaiting.forEach(entry -> list.add(entry.copy()));
            tag.put(WAITING, list);
        }
        if (!dust.amounts().isEmpty()) {
            com.voidreclaimer.dust.DustData.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, dust).ifSuccess(saved -> tag.put(DUST, saved));
        }
        if (carriedRolls > 0.0) {
            tag.putDouble(CARRIED, carriedRolls);
        }
    }

    /** The client gets only whether it is formed and the energy it holds: what it holds is read on the server. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return shownTag(formed, stored, dust, reading, waitingCount());
    }

    /**
     * What a client is sent of an extractor, for its goggles, Jade and screen: its form, power, dust, last reading and how many items wait.
     * Public so a picture of its screen ({@code /vrphoto screen matter_extractor}) loads a made-up one the way a client does.
     */
    public static CompoundTag shownTag(boolean formed, long stored, com.voidreclaimer.dust.DustData dust, ExtractorReading reading, int waiting) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(FORMED, formed);
        tag.putLong(ENERGY, stored);
        if (!dust.amounts().isEmpty()) {
            com.voidreclaimer.dust.DustData.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, dust).ifSuccess(saved -> tag.put(DUST, saved));
        }
        CompoundTag read = new CompoundTag();
        read.putString("why", reading.why().name());
        read.putString("standing", reading.standing().name());
        read.putDouble("depth", reading.depth());
        read.putLong("hole", reading.hole());
        read.putDouble("share", reading.share());
        read.putInt("sharing", reading.sharing());
        read.putDouble("rolls_per_minute", reading.rollsPerMinute());
        read.putDouble("working_band", reading.workingBand());
        tag.put(READING, read);
        tag.putInt(WAITING_SHOWN, waiting);
        return tag;
    }

    /** A reading sent in an update tag; {@link ExtractorReading#NONE} for one this build cannot read. */
    static ExtractorReading readingFrom(CompoundTag read) {
        try {
            return new ExtractorReading(ExtractorReading.Why.valueOf(read.getString("why")),
                    com.voidreclaimer.api.blackhole.VesselStanding.Standing.valueOf(read.getString("standing")), read.getDouble("depth"),
                    read.getLong("hole"), read.getDouble("share"), read.getInt("sharing"), read.getDouble("rolls_per_minute"),
                    read.getDouble("working_band"));
        } catch (IllegalArgumentException unknown) {
            return ExtractorReading.NONE;
        }
    }

    /** Sends the client its update tag when what its goggles and Jade show has changed: its form, power (by the 1,000 FE), reading, dust or what waits. */
    private void sendIfShownChanged() {
        int shown = java.util.Objects.hash(formed, stored / 1_000L, reading, dust, waitingCount());
        if (shown != sent && level != null) {
            sent = shown;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** How many items wait for room in its output: counted on the server, as last sent on the client. */
    public int waitingCount() {
        return level != null && level.isClientSide() ? waitingShown : waiting.stream().mapToInt(net.minecraft.world.item.ItemStack::getCount).sum();
    }

    @Override
    public boolean addToGoggleTooltip(java.util.List<net.minecraft.network.chat.Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return com.voidreclaimer.machine.MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    /** Its power, whether it works or what stops it, its dust store kind by kind and what waits: for goggles and Jade. */
    @Override
    public void addMachineLines(java.util.List<net.minecraft.network.chat.Component> lines) {
        com.voidreclaimer.machine.MachineGoggles.energy(lines, (int) Math.min(Integer.MAX_VALUE, stored), (int) Math.min(Integer.MAX_VALUE, capacity()));
        lines.add(MatterExtractorBlock.status(this).withStyle(net.minecraft.ChatFormatting.GRAY));
        String most = com.voidreclaimer.dust.DustTransfer.shown(dustCapacity());
        var access = level == null ? null : level.registryAccess();
        new java.util.TreeMap<>(dust.amounts()).forEach((kind, amount) -> lines.add(net.minecraft.network.chat.Component.translatable(
                "goggles.void_reclaimer.dust_tank.kind", access == null ? net.minecraft.network.chat.Component.literal(kind.toString())
                        : com.voidreclaimer.dust.DustKinds.name(access, kind), com.voidreclaimer.dust.DustTransfer.shown(amount), most)
                .withStyle(net.minecraft.ChatFormatting.GRAY)));
        int waits = waitingCount();
        if (waits > 0) {
            lines.add(net.minecraft.network.chat.Component.translatable(waits == 1 ? "goggles.void_reclaimer.matter_extractor.waiting_one"
                    : "goggles.void_reclaimer.matter_extractor.waiting", waits)
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        formed = tag.getBoolean(FORMED);
        stored = Math.max(0L, tag.getLong(ENERGY));
        // What waited is read first: a save with more slots than this build's adds the rest to it. A stack that can't be read whole is
        // kept as saved and written back, never dropped (extensibility rule 9; known issue extractor-output-unread).
        waiting.clear();
        net.minecraft.nbt.ListTag unreadWaiting = new net.minecraft.nbt.ListTag();
        for (CompoundTag saved : com.voidreclaimer.registry.SavedStacks.entries(tag.getList(WAITING, net.minecraft.nbt.Tag.TAG_COMPOUND))) {
            var read = com.voidreclaimer.registry.SavedStacks.readWhole(registries, saved);
            if (read.isPresent()) {
                waiting.add(read.get());
            } else {
                unreadWaiting.add(saved);
            }
        }
        keptWaiting = com.voidreclaimer.registry.SavedStacks.keptAsSaved(unreadWaiting);
        keptWaiting.forEach(entry -> com.voidreclaimer.VoidReclaimer.LOGGER.warn("A Matter Extractor at {} keeps {} as saved: it can't be read (a missing mod?)",
                worldPosition, entry.getString("id")));
        keptOutput = java.util.List.of();
        if (tag.contains(OUTPUT)) {
            // Read as its handler saves it (a size, and each stack with its slot), strictly. A save made with another size: keep what fits
            // this build's slots, and let the rest wait. Every stack that reads has room (a slot past the output's is one that waits): one kept
            // as saved for want of room would be seen by no pipe, screen or peripheral (its mod back while the output was full, or a damaged
            // size), so only what can't be read is kept.
            CompoundTag saved = tag.getCompound(OUTPUT);
            int size = saved.contains("Size", net.minecraft.nbt.Tag.TAG_INT) ? Math.max(0, saved.getInt("Size")) : OUTPUT_SLOTS;
            java.util.List<CompoundTag> entries = com.voidreclaimer.registry.SavedStacks.entries(saved.getList(com.voidreclaimer.registry.SavedStacks.ITEMS,
                    net.minecraft.nbt.Tag.TAG_COMPOUND));
            java.util.List<net.minecraft.world.item.ItemStack> held = net.minecraft.core.NonNullList.withSize(Math.max(size, OUTPUT_SLOTS) + entries.size(),
                    net.minecraft.world.item.ItemStack.EMPTY);
            keptOutput = com.voidreclaimer.registry.SavedStacks.fill(entries, held, entry -> entry.getInt("Slot"), entry -> entry, registries,
                    "A Matter Extractor's output");
            output.setSize(OUTPUT_SLOTS);
            for (int slot = 0; slot < held.size(); slot++) {
                if (slot < OUTPUT_SLOTS) {
                    output.setStackInSlot(slot, held.get(slot));
                } else if (!held.get(slot).isEmpty()) {
                    waiting.add(held.get(slot));
                }
            }
        }
        dust = !tag.contains(DUST) ? com.voidreclaimer.dust.DustData.EMPTY : com.voidreclaimer.dust.DustData.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag.get(DUST))
                .resultOrPartial(error -> com.voidreclaimer.VoidReclaimer.LOGGER.error("A Matter Extractor at {} could not read its dust: {}", worldPosition, error))
                .orElse(com.voidreclaimer.dust.DustData.EMPTY);
        if (tag.contains(READING)) {
            reading = readingFrom(tag.getCompound(READING));
        }
        waitingShown = Math.max(0, tag.getInt(WAITING_SHOWN));
        double carried = tag.getDouble(CARRIED);
        carriedRolls = Double.isFinite(carried) && carried > 0.0 ? Math.min(carried, 1.0) : 0.0;
    }

    /** Takes what it has room for, from any side; gives nothing. */
    private final class Energy implements IEnergyStorage {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            int accepted = (int) Math.max(0L, Math.min(maxReceive, capacity() - stored));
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
            return clamp(stored);
        }

        @Override
        public int getMaxEnergyStored() {
            return clamp(capacity());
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

    /** What automation sees: items come out, nothing goes in. */
    private final class Out implements IItemHandler {
        @Override
        public int getSlots() {
            return OUTPUT_SLOTS;
        }

        @Override
        public net.minecraft.world.item.ItemStack getStackInSlot(int slot) {
            return output.getStackInSlot(slot);
        }

        @Override
        public net.minecraft.world.item.ItemStack insertItem(int slot, net.minecraft.world.item.ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public net.minecraft.world.item.ItemStack extractItem(int slot, int amount, boolean simulate) {
            return output.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return output.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, net.minecraft.world.item.ItemStack stack) {
            return false;
        }
    }

    /** Its dust for a Fabricator: all or nothing each way, and a simulation changes nothing, as a Dust Tank's. */
    private final class Source implements com.voidreclaimer.api.dust.DustSource {
        @Override
        public com.voidreclaimer.api.dust.DustView held() {
            return dust;
        }

        @Override
        public boolean take(java.util.Map<net.minecraft.resources.ResourceLocation, Float> amounts, boolean simulate) {
            if (!com.voidreclaimer.dust.DustTransfer.valid(amounts) || !com.voidreclaimer.dust.DustTransfer.covers(dust, amounts)) {
                return false;
            }
            if (!simulate) {
                setDust(com.voidreclaimer.dust.DustTransfer.minus(dust, amounts));
            }
            return true;
        }

        @Override
        public boolean give(java.util.Map<net.minecraft.resources.ResourceLocation, Float> amounts, boolean simulate) {
            if (!com.voidreclaimer.dust.DustTransfer.valid(amounts) || !com.voidreclaimer.dust.DustTransfer.fits(dust, amounts, dustCapacity())) {
                return false;
            }
            if (!simulate) {
                setDust(com.voidreclaimer.dust.DustTransfer.plus(dust, amounts, dustCapacity()));
            }
            return true;
        }
    }
}
