package com.voidreclaimer.hull;

import com.voidreclaimer.registry.KeepsUnread;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.SavedStacks;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

/** What a {@link Stowage} holds: its rows of items, and every stack of a mod that has gone, as saved. */
public class StowageBlockEntity extends BaseContainerBlockEntity implements KeepsUnread, DropsWhole {
    private static final List<MenuType<ChestMenu>> MENUS = List.of(MenuType.GENERIC_9x1, MenuType.GENERIC_9x2, MenuType.GENERIC_9x3, MenuType.GENERIC_9x4,
            MenuType.GENERIC_9x5, MenuType.GENERIC_9x6);

    private final int rows;
    private NonNullList<ItemStack> items;
    /** Saved stacks that can't be read whole (a mod gone) or have no slot, as saved: written back, never dropped (extensibility rule 9). */
    private List<CompoundTag> kept = List.of();

    public StowageBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STOWAGE.get(), pos, state);
        rows = state.getBlock() instanceof Stowage stowage ? stowage.rows() : 1;
        items = NonNullList.withSize(rows * 9, ItemStack.EMPTY);
    }

    @Override
    public int getContainerSize() {
        return rows * 9;
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    protected Component getDefaultName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new ChestMenu(MENUS.get(rows - 1), id, inventory, this, rows);
    }

    @Override
    public void startOpen(Player player) {
        sound(player, SoundEvents.BARREL_OPEN);
    }

    @Override
    public void stopOpen(Player player) {
        sound(player, SoundEvents.BARREL_CLOSE);
    }

    private void sound(Player player, SoundEvent sound) {
        if (level != null && !level.isClientSide() && !remove && !player.isSpectator()) {
            level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 0.5f, level.random.nextFloat() * 0.1f + 0.9f);
        }
    }

    /** Emptied by a command, or by a ship taking the block aboard: what it kept as saved goes too, for the copy has it. */
    @Override
    public void clearContent() {
        super.clearContent();
        kept = List.of();
    }

    /** As the block breaks: what it kept as saved and can be read now drops as its slots do; the rest goes with its item. */
    void dropKept(Level level) {
        kept = SavedStacks.dropKept(level, worldPosition, kept, entry -> entry, "Stowage");
    }

    /** The contraption put things in it and took things out on the way. */
    @Override
    public void carried(IItemHandler carried) {
        for (int slot = 0; slot < Math.min(items.size(), carried.getSlots()); slot++) {
            items.set(slot, carried.getStackInSlot(slot).copy());
        }
    }

    /** What {@link Stowage#spill} leaves in the world, handed over where Create drops the block itself. */
    @Override
    public void dropBeside(Consumer<ItemStack> drops) {
        items.stream().filter(stack -> !stack.isEmpty()).forEach(stack -> drops.accept(stack.copy()));
        if (level != null) {
            SavedStacks.readable(kept, entry -> entry, level.registryAccess()).forEach(drops);
        }
    }

    @Override
    public List<KeptList> keptLists() {
        return List.of(new KeptList(SavedStacks.ITEMS, entry -> entry, () -> kept, list -> kept = list));
    }

    /**
     * What it can't read goes with its item, whole (L134); what it can read drops, and is never on the item as well.
     */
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
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        SavedStacks.saveItems(tag, items, kept, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
        kept = SavedStacks.loadItems(tag, items, registries, "Stowage");
    }
}
