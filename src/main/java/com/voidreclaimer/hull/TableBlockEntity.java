package com.voidreclaimer.hull;

import com.voidreclaimer.registry.KeepsUnread;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.SavedStacks;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.Clearable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

/** What lies on a {@link TableBlock}: one item, and which way up it was laid. Hands only: no hopper or funnel reaches it. */
public class TableBlockEntity extends BlockEntity implements KeepsUnread, Clearable, DropsWhole {
    private static final String LYING = "lying";
    private static final String TURN = "item_turn";
    /** The ways an item can lie, round the compass. */
    public static final int TURNS = 8;

    private final ItemStackHandler lying = new ItemStackHandler(1) {
        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            changed();
        }
    };
    /** What it was saved with and can't read whole (a gone mod's item), kept as saved, never dropped (extensibility rule 9). Never sent to a client. */
    private List<CompoundTag> kept = List.of();
    private int turn;

    public TableBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TABLE.get(), pos, state);
    }

    /** What lies on it, or nothing. Not to be changed. */
    public ItemStack item() {
        return lying.getStackInSlot(0);
    }

    /** Which way it lies, in {@link #TURNS}ths of a turn. */
    public int turn() {
        return turn;
    }

    /** Whether it holds something this game can't read, from a mod that is gone. */
    public boolean unread() {
        return !kept.isEmpty();
    }

    /** The turn at which an item's top points away from someone who looks along {@code yaw}. */
    public static int turnFor(float yaw) {
        return Mth.positiveModulo(Math.round(yaw * TURNS / 360f), TURNS);
    }

    /** Lays {@code stack} on it, its top away from someone who looks along {@code yaw}. */
    void lay(ItemStack stack, float yaw) {
        turn = turnFor(yaw);
        lying.setStackInSlot(0, stack);
    }

    ItemStack take() {
        ItemStack taken = item();
        lying.setStackInSlot(0, ItemStack.EMPTY);
        return taken;
    }

    /** Its one slot, for tests. */
    public ItemStackHandler slot() {
        return lying;
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Empties it without dropping anything: Sable has copied the block into a ship, or out of one, and removes this one next. */
    @Override
    public void clearContent() {
        lying.setStackInSlot(0, ItemStack.EMPTY);
        kept = List.of();
    }

    @Override
    public List<KeptList> keptLists() {
        return List.of(new KeptList(LYING, entry -> entry, () -> kept, list -> kept = list));
    }

    /** As it breaks: drops what it kept as saved that can be read now; the rest goes with its item. */
    void dropKept(Level level) {
        kept = SavedStacks.dropKept(level, worldPosition, kept, entry -> entry, "A Table");
    }

    /** What its removal leaves in the world, handed over where Create drops the block itself: Create carries none of it as storage. */
    @Override
    public void dropBeside(Consumer<ItemStack> drops) {
        if (!item().isEmpty()) {
            drops.accept(item().copy());
        }
        if (level != null) {
            SavedStacks.readable(kept, entry -> entry, level.registryAccess()).forEach(drops);
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        SavedStacks.carryUnread(components, this, components(), level == null ? null : level.registryAccess());
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        SavedStacks.keepCarried(input.get(ModDataComponents.KEPT_UNREAD.get()), this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        tag.put(LYING, lying.serializeNBT(registries));
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(LYING, SavedStacks.saveHandler(lying, kept, registries));
        tag.putInt(TURN, turn);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        turn = Mth.positiveModulo(tag.getInt(TURN), TURNS);
        kept = SavedStacks.loadHandler(tag.getCompound(LYING), lying, registries, "A Table's item");
    }
}
