package com.voidreclaimer.monolith;

import com.voidreclaimer.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/** The Monolith's screen: its state in a few lines, and its slots, which a player can empty and nothing can fill. */
public class MonolithMenu extends AbstractContainerMenu {
    public static final int POWER = 0;
    public static final int TRUST = 1;
    public static final int HOUSES = 2;
    public static final int HOUSES_ALLOWED = 3;
    public static final int VILLAGERS = 4;
    public static final int SHIELD_READY = 5;
    private static final int DATA = 6;
    /** The button that raises the Climate Shield, once all four pylons are full. */
    public static final int RAISE_SHIELD = 0;
    public static final int SLOT_X = 8;
    public static final int TRIBUTES_Y = 66;
    public static final int INVENTORY_Y = 96;
    public static final int HOTBAR_Y = 154;
    /** A screen can be opened from any stone of the shape, so this is about its height, not an arm's length. */
    private static final double REACH = 40.0;
    private static final int STEP = 18;
    private static final int COLUMNS = 9;
    private static final int INVENTORY_END = MonolithBlockEntity.SLOTS + 27 + COLUMNS;

    private final BlockPos pos;
    private final ContainerData data;

    /** On the client: the slots and numbers arrive from the server. */
    public MonolithMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, new ItemStackHandler(MonolithBlockEntity.SLOTS), new SimpleContainerData(DATA), buffer.readBlockPos());
    }

    public MonolithMenu(int id, Inventory inventory, IItemHandler tributes, ContainerData data, BlockPos pos) {
        super(ModMenus.MONOLITH.get(), id);
        this.pos = pos;
        this.data = data;
        for (int slot = 0; slot < MonolithBlockEntity.SLOTS; slot++) {
            addSlot(new SlotItemHandler(tributes, slot, SLOT_X + slot * STEP, TRIBUTES_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < COLUMNS; col++) {
                addSlot(new Slot(inventory, COLUMNS + row * COLUMNS + col, SLOT_X + col * STEP, INVENTORY_Y + row * STEP));
            }
        }
        for (int col = 0; col < COLUMNS; col++) {
            addSlot(new Slot(inventory, col, SLOT_X + col * STEP, HOTBAR_Y));
        }
        addDataSlots(data);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        return id == RAISE_SHIELD && player.level() instanceof net.minecraft.server.level.ServerLevel level && com.voidreclaimer.shield.Pylons.raiseBy(level, player);
    }

    public int value(int index) {
        return data.get(index);
    }

    /** A click with shift takes a tribute, and nothing goes the other way. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (index >= MonolithBlockEntity.SLOTS || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (!moveItemStackTo(stack, MonolithBlockEntity.SLOTS, INVENTORY_END, true)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockEntity(pos) instanceof MonolithBlockEntity && pos.distToCenterSqr(player.position()) <= REACH * REACH;
    }
}
