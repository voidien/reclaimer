package com.voidreclaimer.recycler;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.api.dust.DustView;
import com.voidreclaimer.api.event.ItemRecycleEvent;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustFluidHandler;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.dust.DustTankBlockEntity;
import com.voidreclaimer.dust.DustTransfer;
import com.voidreclaimer.hull.DropsWhole;
import com.voidreclaimer.machine.HoldsItems;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.machine.press.PressMotion;
import com.voidreclaimer.registry.KeepsUnread;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModSounds;
import com.voidreclaimer.registry.SavedStacks;
import com.voidreclaimer.replicator.DustCost;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * The Recycler (the owner's answers of 2026-12-25, rows {@code n1226c-recycler-*}): one item at a time from its slot back into dust, in
 * {@code recycler.ticks} at {@code recycler.energyPerTick} Forge Energy a tick. What an item gives, and what is refused, is
 * {@link Recycling}'s answer and then {@link ItemRecycleEvent}'s; why it stands still is {@link RecyclerWork}'s.
 *
 * <p>An item is used up at the end of its time, in the tick its dust goes into the tank, and work on it starts only when the tank has room for
 * all of that dust. The slot takes anything; what is refused stays there until a hand, a hopper or a funnel takes it out again.
 */
public class RecyclerBlockEntity extends BlockEntity implements IHaveGoggleInformation, MachineGoggles.Readout, HoldsItems, KeepsUnread, DropsWhole {
    /** Ticks between looks at whether its goggles say something new. */
    private static final int TELL_TICKS = 10;

    private static final String INVENTORY = "inventory", ENERGY = "energy", PROGRESS = "progress", DUST = "held_dust", OFF = "switched_off", STATUS = "recycler_status";

    private final ItemStackHandler inventory = new ItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            // More of the same is no new question.
            changed |= !ItemStack.isSameItemSameComponents(asked, getStackInSlot(0));
            touched();
        }
    };
    /** What it was saved with and can't read whole, kept as saved (extensibility rule 9). Never sent to a client. */
    private List<CompoundTag> kept = List.of();
    private final IItemHandler items = new Items();
    private final IEnergyStorage energy = new Energy();
    private final DustSource source = new Tank();

    private int stored;
    private int progress;
    private DustData dust = DustData.EMPTY;
    private boolean enabled = true;
    private String status = RecyclerWork.EMPTY;

    /** The last word on what is in the slot, null for nothing there, as of the last look; {@code asked} is one of what it is about. */
    @Nullable
    private RecyclerWork.Verdict verdict;
    private ItemStack asked = ItemStack.EMPTY;
    private boolean changed = true;
    /** Ticks since it last asked about an item it refuses. */
    private int waited;
    /** The recipes the verdict is from: a reload brings a new manager. */
    @Nullable
    private RecipeManager recipes;
    /** Whether anything its goggles show may have changed since the clients were told, and what they were told. */
    private boolean untold = true;
    private int told;
    /** Whether the last tick used an item up: the clients are told on the next one, when it is known whether another begins. */
    private boolean finished;
    /** Ticks since it last worked, for its lights. */
    private int idle;
    /** The game's time when it last ground aloud. */
    private long ground = -RecyclerMotion.GRIND_TICKS;
    /** A client's own: its rollers' speed and how far they have turned, and how far into the item it is drawn, each now and a tick ago. */
    private float speed, turned, turnedBefore;
    private int drawn, drawnBefore;

    public RecyclerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RECYCLER.get(), pos, state);
    }

    // ---- Work ------------------------------------------------------------------------------------------------------

    static void serverTick(Level level, BlockPos pos, BlockState state, RecyclerBlockEntity recycler) {
        boolean finished = recycler.finished;
        recycler.finished = false;
        recycler.work((ServerLevel) level);
        recycler.idle = RecyclerWork.working(recycler.status) ? 0 : Math.min(recycler.idle + 1, PressMotion.LIGHT_TICKS);
        boolean lit = PressMotion.lit(state.getValue(RecyclerBlock.LIT), recycler.idle);
        if (lit != state.getValue(RecyclerBlock.LIT)) {
            level.setBlock(pos, state.setValue(RecyclerBlock.LIT, lit), Block.UPDATE_CLIENTS);
        }
        if (finished || recycler.untold && (level.getGameTime() + pos.asLong()) % TELL_TICKS == 0) {
            recycler.untold = false;
            int now = MachineGoggles.shown(recycler::addMachineLines);
            if (finished || now != recycler.told) {
                recycler.told = now;
                BlockState is = recycler.getBlockState();
                level.sendBlockUpdated(pos, is, is, Block.UPDATE_CLIENTS);
            }
        }
    }

    /** On a client: counts the work on between two tellings, and turns the rollers while the server says it works. */
    static void clientTick(Level level, BlockPos pos, BlockState state, RecyclerBlockEntity recycler) {
        int ticks = Config.RECYCLER_TICKS.get();
        boolean working = RecyclerWork.working(recycler.status);
        if (working) {
            recycler.progress = Math.min(ticks, recycler.progress + 1);
        }
        recycler.drawnBefore = recycler.drawn;
        recycler.drawn = PressMotion.follow(recycler.drawn, recycler.progress, ticks);
        recycler.speed = RecyclerMotion.speed(recycler.speed, working);
        recycler.turnedBefore = recycler.turned % 360f;
        recycler.turned = recycler.turnedBefore + RecyclerMotion.TURN * recycler.speed;
    }

    /** How far its rollers have turned on a client, in degrees. */
    public float rollersTurned(float partialTick) {
        return turnedBefore + (turned - turnedBefore) * partialTick;
    }

    /** How much of the item still stands between the rollers on a client, 1 to 0. */
    public float itemStands(float partialTick) {
        return RecyclerMotion.stands(drawnBefore, drawn, partialTick, Config.RECYCLER_TICKS.get());
    }

    private void work(ServerLevel level) {
        if (recipes != level.getRecipeManager() || verdict != null && !verdict.taken() && ++waited >= RecyclerWork.ASK_AGAIN_TICKS) {
            changed = true;
        }
        if (changed) {
            look(level);
        }
        int perTick = Config.RECYCLER_ENERGY.get();
        String now = RecyclerWork.status(Config.isEnabled("recycler"), enabled, verdict, () -> level.hasNeighborSignal(worldPosition),
                verdict == null || DustTransfer.fits(dust, verdict.dust().amounts(), capacity()), stored >= perTick);
        if (!now.equals(status)) {
            status = now;
            untold = true;
        }
        if (RecyclerWork.working(now)) {
            stored -= perTick;
            if (RecyclerMotion.grinds(level.getGameTime(), ground)) {
                ground = level.getGameTime();
                level.playSound(null, worldPosition, ModSounds.RECYCLER_GRIND.get(), SoundSource.BLOCKS, 0.5f, 1f);
            }
            if (++progress >= Config.RECYCLER_TICKS.get()) {
                progress = 0;
                dust = DustTransfer.plus(dust, verdict.dust().amounts(), capacity());
                ItemStack stack = inventory.getStackInSlot(0);
                inventory.setStackInSlot(0, stack.copyWithCount(stack.getCount() - 1));
                changed = true; // each item is asked about for itself
                finished = true;
                level.playSound(null, worldPosition, ModSounds.RECYCLER_DONE.get(), SoundSource.BLOCKS, 0.5f, 1f);
            }
            touched();
        }
    }

    /** Asks what becomes of the item in the slot. Work done on another one counts for nothing. */
    private void look(ServerLevel level) {
        changed = false;
        waited = 0;
        recipes = level.getRecipeManager();
        ItemStack stack = inventory.getStackInSlot(0);
        if (!ItemStack.isSameItemSameComponents(asked, stack)) {
            progress = 0;
            asked = stack.copyWithCount(1);
        }
        if (stack.isEmpty()) {
            verdict = null;
            return;
        }
        RecycleRules.Answer answer = Recycling.of(recipes, level.registryAccess(), asked);
        ItemRecycleEvent event = new ItemRecycleEvent(level, worldPosition, asked, answer.dust().amounts());
        // Should a listener throw, the answer for the last item must not stand for this one, and it is asked again.
        verdict = null;
        changed = true;
        if (answer.outcome().taken()) {
            NeoForge.EVENT_BUS.post(event);
        }
        changed = false;
        verdict = RecyclerWork.verdict(answer, event.isCanceled(), new DustCost(event.getDust()), capacity());
    }

    /** Something saved has changed. */
    private void touched() {
        untold = true;
        if (level != null && !level.isClientSide()) {
            level.blockEntityChanged(worldPosition);
        }
    }

    // ---- What it says ----------------------------------------------------------------------------------------------

    /** What it does, one of {@link RecyclerWork}'s words, as of its last tick. */
    public String status() {
        return status;
    }

    /** How far it is with the item it works on, 0 to 1. */
    public float progress() {
        return Math.min(1f, (float) progress / Config.RECYCLER_TICKS.get());
    }

    /** Whether it may work: a computer switches it off and on. */
    public boolean enabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        if (this.enabled != enabled) {
            this.enabled = enabled;
            touched();
        }
    }

    public int storedEnergy() {
        return stored;
    }

    public static int energyCapacity() {
        return RecyclerWork.capacity(Config.RECYCLER_ENERGY.get(), Config.RECYCLER_TICKS.get());
    }

    /** The dust in its tank. */
    public DustData dust() {
        return dust;
    }

    /** The most of each kind its tank holds: as much as a Dust Tank. */
    public static float capacity() {
        return DustTankBlockEntity.capacity();
    }

    /** What it does, or what stops it, as a line. */
    public Component statusLine() {
        return line(status);
    }

    private Component line(String word) {
        return Component.translatable("goggles.void_reclaimer.recycler." + word, Math.round(progress() * 100f))
                .withStyle(word.equals(RecyclerWork.RECYCLING) || word.equals(RecyclerWork.EMPTY) ? ChatFormatting.GRAY : ChatFormatting.GOLD);
    }

    /** What the player who just put something in should know at once: why it is not taken, or that it goes for nothing; null for neither. */
    @Nullable
    Component warning() {
        if (changed && level instanceof ServerLevel server) {
            look(server);
        }
        if (verdict == null || verdict.taken() && !verdict.dust().isFree()) {
            return null;
        }
        return line(verdict.taken() ? RecyclerWork.TAKING_ISSUED : verdict.refused());
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    @Override
    public void addMachineLines(List<Component> lines) {
        lines.add(statusLine());
        ItemStack in = inventory.getStackInSlot(0);
        if (!in.isEmpty()) {
            MachineGoggles.say(lines, ChatFormatting.GRAY, "items", in.getHoverName(), in.getCount());
        }
        var access = level == null ? null : level.registryAccess();
        dust.amounts().forEach((kind, amount) -> MachineGoggles.say(lines, ChatFormatting.GRAY, "dust_tank.kind",
                access == null ? Component.literal(kind.toString()) : DustKinds.name(access, kind), DustTransfer.shown(amount), DustTransfer.shown(capacity())));
        MachineGoggles.energy(lines, stored, energyCapacity());
    }

    // ---- Things in and out -----------------------------------------------------------------------------------------

    /** What automation and a hand see: anything goes in, and only what it refuses comes out. */
    public IItemHandler items() {
        return items;
    }

    @Override
    public ItemStackHandler inventory() {
        return inventory;
    }

    public IEnergyStorage energy() {
        return energy;
    }

    /** Its dust tank, for a pipe or a bucket: dust comes out, as the dust fluid, and none goes in. */
    public IFluidHandler fluids() {
        return new DustFluidHandler(source, capacity(), false);
    }

    /** Whether what is in its slot is refused, by its last look; false when that look is out of date. */
    boolean refuses() {
        return !changed && verdict != null && !verdict.taken();
    }

    /** Hands {@code player} what is in the slot; whether there was anything. */
    boolean give(Player player) {
        ItemStack out = inventory.getStackInSlot(0);
        if (out.isEmpty()) {
            return false;
        }
        inventory.setStackInSlot(0, ItemStack.EMPTY);
        if (player.getMainHandItem().isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, out);
        } else {
            player.getInventory().placeItemBackInInventory(out);
        }
        return true;
    }

    /** Gives the body what dust fits in its reserve, and says how much; whether it gave any. */
    boolean dustTo(ServerPlayer player) {
        DustData body = player.getData(ModAttachments.DUST);
        float reserve = DustData.capacity(player);
        Map<ResourceLocation, Float> moved = DustTransfer.whatFits(dust, body, reserve);
        if (moved.isEmpty()) {
            return false;
        }
        dust = DustTransfer.minus(dust, moved);
        touched();
        player.setData(ModAttachments.DUST, DustTransfer.plus(body, moved, reserve));
        player.displayClientMessage(Component.translatable("message.void_reclaimer.dust_tank.took", DustTransfer.shown(DustTransfer.total(moved))), true);
        return true;
    }

    // ---- Moved, broken, saved --------------------------------------------------------------------------------------

    @Override
    public List<KeptList> keptLists() {
        return List.of(new KeptList(INVENTORY, entry -> entry, () -> kept, list -> kept = list));
    }

    @Override
    public void dropKeptAsItBreaks(Level level) {
        kept = SavedStacks.dropKept(level, worldPosition, kept, entry -> entry, "A Recycler");
    }

    /** Emptied without a drop: Sable has copied the block, or a command replaces it. */
    @Override
    public void clearContent() {
        HoldsItems.super.clearContent();
        dust = DustData.EMPTY;
        touched();
    }

    /** Where Create drops the block itself, what is in its slot falls beside it: Create carries none of it as storage. */
    @Override
    public void dropBeside(Consumer<ItemStack> drops) {
        if (!inventory.getStackInSlot(0).isEmpty()) {
            drops.accept(inventory.getStackInSlot(0).copy());
        }
        if (level != null) {
            SavedStacks.readable(kept, entry -> entry, level.registryAccess()).forEach(drops);
        }
    }

    /** Its item carries its dust, as a Powered Press's does, and what it could not read (L134). */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        SavedStacks.carryUnread(components, this, components(), level == null ? null : level.registryAccess());
        if (dust.total() > 0f) {
            components.set(ModDataComponents.HELD_DUST.get(), dust);
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        SavedStacks.keepCarried(input.get(ModDataComponents.KEPT_UNREAD.get()), this);
        DustData carried = input.get(ModDataComponents.HELD_DUST.get());
        if (carried != null) {
            dust = carried;
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(DUST);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        write(tag, registries, List.of());
        tag.putString(STATUS, status);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        write(tag, registries, kept);
    }

    private void write(CompoundTag tag, HolderLookup.Provider registries, List<CompoundTag> unread) {
        tag.put(INVENTORY, SavedStacks.saveHandler(inventory, unread, registries));
        tag.putInt(ENERGY, stored);
        tag.putInt(PROGRESS, progress);
        tag.putBoolean(OFF, !enabled);
        DustData.CODEC.encodeStart(NbtOps.INSTANCE, dust).ifSuccess(saved -> tag.put(DUST, saved))
                .ifError(error -> VoidReclaimer.LOGGER.error("A Recycler at {} could not save its dust: {}", worldPosition, error.message()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        kept = SavedStacks.loadHandler(tag.getCompound(INVENTORY), inventory, registries, "A Recycler", false);
        stored = Math.max(0, tag.getInt(ENERGY));
        progress = Math.max(0, tag.getInt(PROGRESS));
        enabled = !tag.getBoolean(OFF);
        dust = !tag.contains(DUST) ? DustData.EMPTY : DustData.CODEC.parse(NbtOps.INSTANCE, tag.get(DUST))
                .resultOrPartial(error -> VoidReclaimer.LOGGER.error("A Recycler at {} could not read its dust: {}", worldPosition, error)).orElse(DustData.EMPTY);
        if (tag.contains(STATUS)) {
            status = tag.getString(STATUS);
        }
        asked = inventory.getStackInSlot(0).copyWithCount(1); // the progress saved is this item's
        changed = true;
    }

    /** Anything goes in, and stays while it is waiting its turn; only what the Recycler refuses can be taken out again. */
    private final class Items implements IItemHandler {
        @Override
        public int getSlots() {
            return inventory.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return inventory.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return inventory.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return refuses() ? inventory.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return inventory.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return true;
        }
    }

    /** Forge Energy in from any side, none out. */
    private final class Energy implements IEnergyStorage {
        @Override
        public int receiveEnergy(int most, boolean simulate) {
            int taken = Math.max(0, Math.min(most, energyCapacity() - stored));
            if (taken > 0 && !simulate) {
                stored += taken;
                touched();
            }
            return taken;
        }

        @Override
        public int extractEnergy(int most, boolean simulate) {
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

    /** Its tank as the dust fluid's handler reads it: dust comes out, and none goes in. */
    private final class Tank implements DustSource {
        @Override
        public DustView held() {
            return dust;
        }

        @Override
        public boolean take(Map<ResourceLocation, Float> amounts, boolean simulate) {
            if (!DustTransfer.valid(amounts) || !DustTransfer.covers(dust, amounts)) {
                return false;
            }
            if (!simulate) {
                dust = DustTransfer.minus(dust, amounts);
                touched();
            }
            return true;
        }

        @Override
        public boolean give(Map<ResourceLocation, Float> amounts, boolean simulate) {
            return false;
        }
    }
}
