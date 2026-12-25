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
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

/** What a {@link ShelfBlock} shows: one item a place, by the block's {@link ShelfBlock.Layout}. Hands only: no hopper or funnel reaches it. */
public class ShelfBlockEntity extends BlockEntity implements KeepsUnread, Clearable, DropsWhole {
    private static final String SHOWN = "shown";

    private final ItemStackHandler shown;
    /** What it was saved with and can't read whole (a gone mod's item), kept as saved, never dropped (extensibility rule 9). Never sent to a client. */
    private List<CompoundTag> kept = List.of();

    public ShelfBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SHELF.get(), pos, state);
        shown = new ItemStackHandler(state.getBlock() instanceof ShelfBlock shelf ? shelf.layout().places() : ShelfBlock.Layout.SHELF.places()) {
            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }

            @Override
            protected void onContentsChanged(int slot) {
                changed();
            }
        };
    }

    /** How many places it has. */
    public int places() {
        return shown.getSlots();
    }

    /** What is on {@code place}, or nothing. Not to be changed. */
    public ItemStack item(int place) {
        return shown.getStackInSlot(place);
    }

    public boolean isEmpty() {
        for (int place = 0; place < places(); place++) {
            if (!item(place).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** How many things it holds that this game can't read, from a mod that is gone. */
    public int unread() {
        return kept.size();
    }

    void put(int place, ItemStack stack) {
        shown.setStackInSlot(place, stack);
    }

    ItemStack take(int place) {
        ItemStack taken = item(place);
        shown.setStackInSlot(place, ItemStack.EMPTY);
        return taken;
    }

    /** Its places, for tests. */
    public ItemStackHandler slots() {
        return shown;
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
        for (int place = 0; place < places(); place++) {
            shown.setStackInSlot(place, ItemStack.EMPTY);
        }
        kept = List.of();
    }

    @Override
    public List<KeptList> keptLists() {
        return List.of(new KeptList(SHOWN, entry -> entry, () -> kept, list -> kept = list));
    }

    /** As it breaks: drops all it shows, and what it kept as saved that can be read now; the rest goes with its item. */
    void drop(Level level) {
        kept = SavedStacks.dropKept(level, worldPosition, kept, entry -> entry, "A shelf");
        for (int place = 0; place < places(); place++) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), take(place));
        }
    }

    /** What {@link #drop} leaves in the world, handed over where Create drops the block itself: Create carries none of it as storage. */
    @Override
    public void dropBeside(Consumer<ItemStack> drops) {
        for (int place = 0; place < places(); place++) {
            if (!item(place).isEmpty()) {
                drops.accept(item(place).copy());
            }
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
        tag.put(SHOWN, shown.serializeNBT(registries));
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(SHOWN, SavedStacks.saveHandler(shown, kept, registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        kept = SavedStacks.loadHandler(tag.getCompound(SHOWN), shown, registries, "A shelf's item");
    }
}
