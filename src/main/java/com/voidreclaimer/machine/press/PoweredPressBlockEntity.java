package com.voidreclaimer.machine.press;

import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.kinetics.press.PressingRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.foundation.recipe.RecipeApplier;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.api.dust.DustView;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustFluidHandler;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.dust.DustTransfer;
import com.voidreclaimer.fabricator.DustLinks;
import com.voidreclaimer.hull.DropsWhole;
import com.voidreclaimer.machine.HoldsItems;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.registry.KeepsUnread;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModSounds;
import com.voidreclaimer.registry.SavedStacks;
import java.util.ArrayList;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * The Powered Press (the owner's answers of 2026-12-25, rows {@code n1225w-press-*}): what lies on its four pads is pressed in one stroke of
 * {@code press.ticks}, by Create's own pressing recipes, an assembly line's press step among them. It takes {@code press.energyPerTick} Forge
 * Energy each tick it works and one Metallic dust for {@code press.itemsPerDust} things; the sums are {@link PressRules}.
 *
 * <p>A stroke starts as soon as one pad holds something it can press, and presses all that lies there as the ram lands. Its results are worked out
 * once, then the pads are emptied and the dust taken, in one tick. What finds no room in the output is held under the ram (the last slots, which
 * no pipe sees) and goes out first; while any is held it presses nothing more.
 *
 * <p>Short of dust for what lies on its pads, it draws Metallic dust from the Dust Tanks touching it ({@link #draw}); it puts none back.
 */
public class PoweredPressBlockEntity extends BlockEntity implements IHaveGoggleInformation, MachineGoggles.Readout, HoldsItems, KeepsUnread, DropsWhole {
    private static final int HELD = PressRules.PADS + PressRules.OUTPUTS;
    /** Slots for held results: a pressing recipe gives two at most and what its item leaves, from each pad. */
    private static final int HELD_SLOTS = 3 * PressRules.PADS;
    /** Ticks between looks at whether its goggles say something new. */
    private static final int TELL_TICKS = 10;

    private static final String INVENTORY = "inventory", ENERGY = "energy", PROGRESS = "progress", DUST = "held_dust", PAID = "dust_paid", OFF = "switched_off", STATUS = "press_status";

    private final ItemStackHandler inventory = new ItemStackHandler(HELD + HELD_SLOTS) {
        @Override
        public int getSlotLimit(int slot) {
            return slot < PressRules.PADS ? 1 : super.getSlotLimit(slot);
        }

        @Override
        protected void onContentsChanged(int slot) {
            changed = true;
            touched();
        }
    };
    /** What it was saved with and can't read whole, kept as saved (extensibility rule 9). Never sent to a client. */
    private List<CompoundTag> kept = List.of();
    private final IItemHandler items = new Items();
    private final IEnergyStorage energy = new Energy();
    private final IFluidHandler fluids = new DustFluidHandler(new Tank(), PressRules.DUST_CAPACITY, true);

    private int stored;
    private int progress;
    private DustData dust = DustData.EMPTY;
    /** How many more things the dust already taken pays for. */
    private int paid;
    private boolean enabled = true;
    private String status = PressRules.EMPTY;

    /** Whether each pad holds something it can press, as of the last look; looked at again when a slot changes or the recipes are loaded anew. */
    private final boolean[] ready = new boolean[PressRules.PADS];
    private int readyPads;
    private boolean holding;
    private boolean changed = true;
    /** The recipes those answers are from: a reload brings a new manager. */
    @Nullable
    private RecipeManager recipes;
    /** The last thing a pipe or a hand offered, and whether it can be pressed: a funnel asks again and again. */
    private ItemStack asked = ItemStack.EMPTY;
    private boolean answer;
    /** Whether anything its goggles show may have changed since the clients were told, and what they were told. */
    private boolean untold = true;
    private int told;
    /** Whether the last tick ended a stroke: the clients are told on the next one, when it is known whether another begins. */
    private boolean landed;
    /** Ticks since it last worked, for its lights. */
    private int idle;
    /** A client's own: how far into the stroke the ram is drawn, now and a tick ago ({@link PressMotion#follow}). */
    private int drawn, drawnBefore;

    public PoweredPressBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.POWERED_PRESS.get(), pos, state);
    }

    // ---- Work ------------------------------------------------------------------------------------------------------

    static void serverTick(Level level, BlockPos pos, BlockState state, PoweredPressBlockEntity press) {
        boolean landed = press.landed;
        press.landed = false;
        press.work((ServerLevel) level);
        press.idle = press.status.equals(PressRules.PRESSING) ? 0 : Math.min(press.idle + 1, PressMotion.LIGHT_TICKS);
        boolean lit = PressMotion.lit(state.getValue(PoweredPressBlock.LIT), press.idle);
        if (lit != state.getValue(PoweredPressBlock.LIT)) {
            level.setBlock(pos, state.setValue(PoweredPressBlock.LIT, lit), Block.UPDATE_CLIENTS);
        }
        if (landed || press.untold && press.beat(level)) {
            press.untold = false;
            int now = 31 * MachineGoggles.shown(press::addMachineLines) + press.padsShown();
            if (landed || now != press.told) {
                press.told = now;
                BlockState is = press.getBlockState();
                level.sendBlockUpdated(pos, is, is, Block.UPDATE_CLIENTS);
            }
        }
    }

    /** One tick in {@link #TELL_TICKS}, not the same one for every press. */
    private boolean beat(Level level) {
        return (level.getGameTime() + worldPosition.asLong()) % TELL_TICKS == 0;
    }

    /** What lies on its pads, as a number: one thing swapped for another there, or a finished one taken out, is told too. */
    private int padsShown() {
        int hash = 0;
        for (int slot : lying()) {
            hash = 31 * hash + (slot < 0 ? 0 : ItemStack.hashItemAndComponents(inventory.getStackInSlot(slot)));
        }
        return hash;
    }

    /** The slot whose thing lies on each pad, -1 for none ({@link PressMotion#lying}). */
    public int[] lying() {
        int[] counts = new int[HELD];
        for (int slot = 0; slot < HELD; slot++) {
            counts[slot] = inventory.getStackInSlot(slot).getCount();
        }
        return PressMotion.lying(counts);
    }

    /** On a client: counts the stroke on between two tellings, and brings the ram after it. */
    static void clientTick(Level level, BlockPos pos, BlockState state, PoweredPressBlockEntity press) {
        int ticks = Config.PRESS_TICKS.get();
        if (press.status.equals(PressRules.PRESSING)) {
            press.progress = Math.min(ticks, press.progress + 1);
        }
        press.drawnBefore = press.drawn;
        press.drawn = PressMotion.follow(press.drawn, press.progress, ticks);
    }

    /** How far down the ram is drawn on a client, 0 (up) to 1. */
    public float ramDown(float partialTick) {
        return PressMotion.between(drawnBefore, drawn, partialTick, Config.PRESS_TICKS.get());
    }

    private void work(ServerLevel level) {
        forgetOldRecipes(level);
        boolean looked = changed;
        if (changed) {
            changed = false;
            look(level);
        }
        int perTick = Config.PRESS_ENERGY.get();
        String now = statusNow(level, perTick);
        // Only a press at work, or that dust alone keeps from it, asks the tanks: as something changes, and then every TELL_TICKS.
        if ((now.equals(PressRules.PRESSING) || now.equals(PressRules.NO_DUST)) && affordable() < readyPads && (looked || !now.equals(status) || beat(level)) && draw(level)) {
            now = statusNow(level, perTick);
        }
        if (!now.equals(status)) {
            status = now;
            untold = true;
        }
        if (now.equals(PressRules.PRESSING)) {
            stored -= perTick;
            int ticks = Config.PRESS_TICKS.get();
            if (++progress == PressMotion.hitTick(ticks)) {
                level.playSound(null, worldPosition, ModSounds.POWERED_PRESS_HIT.get(), SoundSource.BLOCKS, 0.6f, 1f);
            }
            if (progress >= ticks) {
                progress = 0;
                landed = true;
                stroke(level);
            }
            touched();
        } else if (progress > 0 && now.equals(PressRules.EMPTY)) {
            progress = 0; // what it was pressing was taken off
            touched();
        }
    }

    private String statusNow(ServerLevel level, int perTick) {
        return PressRules.status(Config.isEnabled("poweredPress"), enabled, holding, readyPads > 0, () -> level.hasNeighborSignal(worldPosition), affordable(), stored >= perTick);
    }

    /**
     * Draws Metallic dust from the dust sources touching it ({@link DustLinks#touching}, as a Fabricator finds them), one after another,
     * as much as {@link PressRules#toDraw} says; whether it got any. What a source refuses is not taken.
     */
    private boolean draw(ServerLevel level) {
        List<DustLinks.Found> beside = DustLinks.touching(level, worldPosition);
        float there = 0f;
        for (DustLinks.Found tank : beside) {
            there += tank.source().held().get(DustKinds.METALLIC);
        }
        float want = PressRules.toDraw(dust.get(DustKinds.METALLIC), there);
        boolean any = false;
        for (DustLinks.Found tank : beside) {
            float part = Math.min(want, tank.source().held().get(DustKinds.METALLIC));
            Map<ResourceLocation, Float> amounts = Map.of(DustKinds.METALLIC, part);
            if (part > PressRules.EPSILON && tank.source().take(amounts, false)) {
                dust = DustTransfer.plus(dust, amounts, PressRules.DUST_CAPACITY);
                want -= part;
                any = true;
            }
        }
        if (any) {
            touched();
        }
        return any;
    }

    private void forgetOldRecipes(ServerLevel level) {
        if (recipes != level.getRecipeManager()) {
            recipes = level.getRecipeManager();
            asked = ItemStack.EMPTY;
            changed = true;
        }
    }

    /** Looks its slots over: puts what it holds back into the output as far as there is room, and asks for each pad whether it can be pressed. */
    private void look(ServerLevel level) {
        if (anyHeld()) {
            List<ItemStack> after = slots();
            for (int slot = HELD; slot < after.size(); slot++) {
                after.set(slot, put(after, after.get(slot), PressRules.PADS, HELD));
            }
            set(after);
        }
        holding = anyHeld();
        readyPads = 0;
        for (int pad = 0; pad < PressRules.PADS; pad++) {
            ItemStack stack = inventory.getStackInSlot(pad);
            ready[pad] = !stack.isEmpty() && recipe(level, stack) != null;
            readyPads += ready[pad] ? 1 : 0;
        }
        changed = false; // what it moved itself needs no second look
    }

    private boolean anyHeld() {
        for (int slot = HELD; slot < inventory.getSlots(); slot++) {
            if (!inventory.getStackInSlot(slot).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** The ram lands: the results of each pad are worked out and find their place, and then the pad is emptied; what they cost is taken last. */
    private void stroke(ServerLevel level) {
        int perDust = Config.PRESS_ITEMS_PER_DUST.get();
        int pressed = 0;
        for (int pad : PressRules.going(ready, affordable())) {
            ItemStack on = inventory.getStackInSlot(pad);
            PressingRecipe recipe = recipe(level, on);
            if (recipe == null) {
                continue;
            }
            List<ItemStack> after = slots();
            boolean fits = true;
            for (ItemStack made : RecipeApplier.applyRecipeOn(level, on.copyWithCount(1), recipe, true)) {
                fits &= put(after, put(after, made, PressRules.PADS, HELD), HELD, after.size()).isEmpty();
            }
            if (fits) {
                after.set(pad, ItemStack.EMPTY);
                set(after);
                pressed++;
            }
        }
        int due = PressRules.dustDue(pressed, paid, perDust);
        paid = PressRules.paidAfter(pressed, paid, perDust);
        if (due > 0) {
            dust = DustTransfer.minus(dust, Map.of(DustKinds.METALLIC, (float) due));
        }
        changed = true;
    }

    /** Create's own look: an assembly line's press step first, then a pressing recipe. */
    @Nullable
    private static PressingRecipe recipe(Level level, ItemStack stack) {
        var step = SequencedAssemblyRecipe.getRecipe(level, stack, AllRecipeTypes.PRESSING.<SingleRecipeInput, PressingRecipe>getType(), PressingRecipe.class);
        return step.or(() -> AllRecipeTypes.PRESSING.<SingleRecipeInput, PressingRecipe>find(new SingleRecipeInput(stack), level)).map(RecipeHolder::value).orElse(null);
    }

    private boolean canPress(ItemStack stack) {
        if (stack.isEmpty() || level == null) {
            return false;
        }
        if (!(level instanceof ServerLevel server)) {
            return recipe(level, stack) != null;
        }
        forgetOldRecipes(server);
        if (asked.isEmpty() || !ItemStack.isSameItemSameComponents(asked, stack)) {
            asked = stack.copyWithCount(1);
            answer = recipe(level, asked) != null;
        }
        return answer;
    }

    private List<ItemStack> slots() {
        List<ItemStack> slots = new ArrayList<>();
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            slots.add(inventory.getStackInSlot(slot).copy());
        }
        return slots;
    }

    private void set(List<ItemStack> slots) {
        for (int slot = 0; slot < slots.size(); slot++) {
            if (!ItemStack.matches(slots.get(slot), inventory.getStackInSlot(slot))) {
                inventory.setStackInSlot(slot, slots.get(slot));
            }
        }
    }

    /** Puts {@code stack} into {@code slots} from {@code first} up to {@code end}, onto its like before into empty ones; gives back what found no room. */
    private static ItemStack put(List<ItemStack> slots, ItemStack stack, int first, int end) {
        ItemStack left = stack.copy();
        for (int slot = first; slot < end && !left.isEmpty(); slot++) {
            ItemStack in = slots.get(slot);
            if (!in.isEmpty() && ItemStack.isSameItemSameComponents(in, left)) {
                int more = Math.min(left.getCount(), in.getMaxStackSize() - in.getCount());
                if (more > 0) {
                    in.grow(more);
                    left.shrink(more);
                }
            }
        }
        for (int slot = first; slot < end && !left.isEmpty(); slot++) {
            if (slots.get(slot).isEmpty()) {
                slots.set(slot, left.split(left.getMaxStackSize()));
            }
        }
        return left;
    }

    /** Something saved has changed. */
    private void touched() {
        untold = true;
        if (level != null && !level.isClientSide()) {
            level.blockEntityChanged(worldPosition);
        }
    }

    // ---- What it says ----------------------------------------------------------------------------------------------

    /** What it does, one of {@link PressRules}'s words, as of its last tick. */
    public String status() {
        return status;
    }

    /** How much of its stroke is done, 0 to 1. */
    public float progress() {
        return Math.min(1f, (float) progress / Config.PRESS_TICKS.get());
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
        return PressRules.capacity(Config.PRESS_ENERGY.get(), Config.PRESS_TICKS.get());
    }

    /** The dust in its tank. */
    public DustData dust() {
        return dust;
    }

    /** How many more things the dust already taken pays for. */
    public int paid() {
        return paid;
    }

    private int affordable() {
        return PressRules.affordable(paid, dust.get(DustKinds.METALLIC), Config.PRESS_ITEMS_PER_DUST.get());
    }

    /** What it does, or what stops it, as a line. */
    public Component statusLine() {
        return Component.translatable("goggles.void_reclaimer.press." + status, Math.round(progress() * 100f))
                .withStyle(status.equals(PressRules.PRESSING) || status.equals(PressRules.EMPTY) ? ChatFormatting.GRAY : ChatFormatting.GOLD);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    @Override
    public void addMachineLines(List<Component> lines) {
        lines.add(statusLine());
        int on = 0, made = 0;
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            int count = inventory.getStackInSlot(slot).getCount();
            on += slot < PressRules.PADS ? count : 0;
            made += slot < PressRules.PADS ? 0 : count;
        }
        MachineGoggles.say(lines, ChatFormatting.GRAY, "press.items", on, PressRules.PADS, made);
        if (Config.PRESS_ITEMS_PER_DUST.get() > 0) {
            MachineGoggles.say(lines, ChatFormatting.GRAY, "press.dust", DustTransfer.shown(dust.get(DustKinds.METALLIC)), DustTransfer.shown(PressRules.DUST_CAPACITY));
        }
        MachineGoggles.energy(lines, stored, energyCapacity());
    }

    // ---- Things in and out -----------------------------------------------------------------------------------------

    /** What automation and a hand see: what it can press goes on the pads, what it made comes out. */
    public IItemHandler items() {
        return items;
    }

    /** Every slot: the pads, the output, then what is held for want of room. */
    @Override
    public ItemStackHandler inventory() {
        return inventory;
    }

    public IEnergyStorage energy() {
        return energy;
    }

    /** Its dust tank, for a pipe or a bucket: Metallic dust, as the dust fluid. */
    public IFluidHandler fluids() {
        return fluids;
    }

    /** Hands {@code player} what is in the slots from {@code first} up to {@code end}, the first stack into the empty hand; whether there was any. */
    boolean give(Player player, int first, int end) {
        boolean any = false;
        for (int slot = first; slot < end; slot++) {
            ItemStack out = inventory.getStackInSlot(slot);
            if (out.isEmpty()) {
                continue;
            }
            inventory.setStackInSlot(slot, ItemStack.EMPTY);
            if (player.getMainHandItem().isEmpty()) {
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, out);
            } else {
                player.getInventory().placeItemBackInInventory(out);
            }
            any = true;
        }
        return any;
    }

    /** Whether an empty hand gives it dust before it takes things off its pads: it has none left to work with, or nothing lies there. */
    boolean wantsDust() {
        for (int pad = 0; pad < PressRules.PADS; pad++) {
            if (!inventory.getStackInSlot(pad).isEmpty()) {
                return affordable() <= 0;
            }
        }
        return Config.PRESS_ITEMS_PER_DUST.get() > 0;
    }

    /** Takes what Metallic dust fits from the body, and says how much; whether it took any. */
    boolean dustFrom(ServerPlayer player) {
        DustData body = player.getData(ModAttachments.DUST);
        float more = Math.min(body.get(DustKinds.METALLIC), PressRules.DUST_CAPACITY - dust.get(DustKinds.METALLIC));
        if (more <= 0f) {
            return false;
        }
        Map<ResourceLocation, Float> moved = Map.of(DustKinds.METALLIC, more);
        player.setData(ModAttachments.DUST, DustTransfer.minus(body, moved));
        dust = DustTransfer.plus(dust, moved, PressRules.DUST_CAPACITY);
        touched();
        player.displayClientMessage(Component.translatable("message.void_reclaimer.press.dust", DustTransfer.shown(more)), true);
        return true;
    }

    // ---- Moved, broken, saved --------------------------------------------------------------------------------------

    @Override
    public List<KeptList> keptLists() {
        return List.of(new KeptList(INVENTORY, entry -> entry, () -> kept, list -> kept = list));
    }

    @Override
    public void dropKeptAsItBreaks(Level level) {
        kept = SavedStacks.dropKept(level, worldPosition, kept, entry -> entry, "A Powered Press");
    }

    /** Emptied without a drop: Sable has copied the block, or a command replaces it. */
    @Override
    public void clearContent() {
        HoldsItems.super.clearContent();
        dust = DustData.EMPTY;
        paid = 0;
        touched();
    }

    /** Where Create drops the block itself, its slots fall beside it: Create carries none of them as storage. */
    @Override
    public void dropBeside(Consumer<ItemStack> drops) {
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            if (!inventory.getStackInSlot(slot).isEmpty()) {
                drops.accept(inventory.getStackInSlot(slot).copy());
            }
        }
        if (level != null) {
            SavedStacks.readable(kept, entry -> entry, level.registryAccess()).forEach(drops);
        }
    }

    /** Its item carries its dust, as a Dust Tank's picked one does, and what it could not read (L134). */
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
        tag.putInt(PAID, paid);
        tag.putBoolean(OFF, !enabled);
        DustData.CODEC.encodeStart(NbtOps.INSTANCE, dust).ifSuccess(saved -> tag.put(DUST, saved))
                .ifError(error -> VoidReclaimer.LOGGER.error("A Powered Press at {} could not save its dust: {}", worldPosition, error.message()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        kept = SavedStacks.loadHandler(tag.getCompound(INVENTORY), inventory, registries, "A Powered Press", false);
        stored = Math.max(0, tag.getInt(ENERGY));
        progress = Math.max(0, tag.getInt(PROGRESS));
        paid = Math.max(0, tag.getInt(PAID));
        enabled = !tag.getBoolean(OFF);
        dust = !tag.contains(DUST) ? DustData.EMPTY : DustData.CODEC.parse(NbtOps.INSTANCE, tag.get(DUST))
                .resultOrPartial(error -> VoidReclaimer.LOGGER.error("A Powered Press at {} could not read its dust: {}", worldPosition, error)).orElse(DustData.EMPTY);
        if (tag.contains(STATUS)) {
            status = tag.getString(STATUS);
        }
        changed = true;
    }

    /** The pads take one thing each that it can press, and give nothing; the output gives, and takes nothing. */
    private final class Items implements IItemHandler {
        @Override
        public int getSlots() {
            return HELD;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return slot < HELD ? inventory.getStackInSlot(slot) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            // A full pad is refused before the recipes are asked.
            return slot < PressRules.PADS && inventory.getStackInSlot(slot).isEmpty() && canPress(stack) ? inventory.insertItem(slot, stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot >= PressRules.PADS && slot < HELD ? inventory.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return inventory.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot < PressRules.PADS && canPress(stack);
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

    /** Its tank as the dust fluid's handler reads it: Metallic dust goes in, none comes out. */
    private final class Tank implements DustSource {
        @Override
        public DustView held() {
            return dust;
        }

        @Override
        public boolean take(Map<ResourceLocation, Float> amounts, boolean simulate) {
            return false;
        }

        @Override
        public boolean give(Map<ResourceLocation, Float> amounts, boolean simulate) {
            if (!DustTransfer.valid(amounts) || !amounts.keySet().stream().allMatch(DustKinds.METALLIC::equals)
                    || !DustTransfer.fits(dust, amounts, PressRules.DUST_CAPACITY)) {
                return false;
            }
            if (!simulate) {
                dust = DustTransfer.plus(dust, amounts, PressRules.DUST_CAPACITY);
                touched();
            }
            return true;
        }
    }
}
