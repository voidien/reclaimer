package com.voidreclaimer.relic;

import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.SavedStacks;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A wreck's locker: {@value #SLOTS} slots, filled from its loot table the first time anything looks inside. */
public class RelicLockerBlockEntity extends RandomizableContainerBlockEntity implements com.voidreclaimer.registry.KeepsUnread {
    private static final int SLOTS = 18;
    private NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    /** Saved stacks that can't be read whole (a mod gone), as saved: written back, never dropped (extensibility rule 9). */
    private java.util.List<CompoundTag> kept = java.util.List.of();

    public RelicLockerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RELIC_LOCKER.get(), pos, state);
    }

    @Override
    public void unpackLootTable(@Nullable Player player) {
        var table = getLootTable();
        super.unpackLootTable(player);
        if (table != null && level instanceof ServerLevel server) {
            RelicBeacons.lockerOpened(server, worldPosition, table);
        }
    }

    /**
     * Emptied by a command or a showcase rebuild, a locker nobody has opened keeps no loot table either: else the block's removal right after
     * would roll its loot and spill it, and count as the locker being looked in.
     */
    @Override
    public void clearContent() {
        setLootTable(null);
        super.clearContent();
        kept = java.util.List.of();
    }

    /**
     * As the block breaks: drops what it kept as saved that can be read now, as its slots drop; the rest stays until the block's item takes
     * it ({@link #collectImplicitComponents}, L134), and is logged.
     */
    void dropKept(net.minecraft.world.level.Level level) {
        kept = SavedStacks.dropKept(level, worldPosition, kept, entry -> entry, "A Relic Locker");
    }

    /** Its one list: the stacks it kept as saved because it can't read them, saved after its slots. */
    @Override
    public java.util.List<com.voidreclaimer.registry.KeepsUnread.KeptList> keptLists() {
        return java.util.List.of(new com.voidreclaimer.registry.KeepsUnread.KeptList(SavedStacks.ITEMS, entry -> entry, () -> kept, list -> kept = list));
    }

    /** What it kept and can't read goes with its item, whole (L134); what can be read drops as its slots do. */
    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        SavedStacks.carryUnread(components, this, components(), level == null ? null : level.registryAccess());
    }

    /** Set down from the item of a broken locker, it keeps again what that locker could not read (L134). */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        SavedStacks.keepCarried(input.get(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get()), this);
    }

    @Override
    public int getContainerSize() {
        return SLOTS;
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
        return Component.translatable("container.void_reclaimer.relic_locker");
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return new ChestMenu(MenuType.GENERIC_9x2, containerId, inventory, this, 2);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!trySaveLootTable(tag)) {
            SavedStacks.saveItems(tag, items, kept, registries);
        } else if (!kept.isEmpty()) {
            // A loot table not yet rolled: its slots are not written, as vanilla's, but what it kept as saved is (L134).
            SavedStacks.saveItems(tag, NonNullList.create(), kept, registries);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        kept = java.util.List.of();
        if (!tryLoadLootTable(tag)) {
            kept = SavedStacks.loadItems(tag, items, registries, "A Relic Locker");
        } else {
            // Beside a loot table its items are only what it kept as saved: kept as they are, read once the loot is rolled and it loads
            // again (L134). A readable one written there by hand is kept too, never dropped; one that holds nothing (air) is not.
            kept = SavedStacks.keptAsSaved(tag.getList(SavedStacks.ITEMS, net.minecraft.nbt.Tag.TAG_COMPOUND));
        }
    }
}
