package com.voidreclaimer.fabricator;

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

/**
 * A Fabricator's screen: its nine output slots, which only give, and the body's inventory. The queue reaches the client with the block
 * (its update tag); the job in front's progress comes here, every tick, so the bar moves smoothly. Jobs are queued and cancelled by
 * {@link com.voidreclaimer.network.FabricatorActionPayload}, which acts only for a player with this menu open on that block.
 */
public class FabricatorMenu extends AbstractContainerMenu {
    public static final int PROGRESS = 0;
    public static final int TOTAL = 1;
    /** 1 when the job in front is done and waits for room in the output. */
    public static final int WAITING = 2;
    /** 1 while the job in front works on Forge Energy. */
    public static final int POWERED = 3;
    public static final int DATA = 4;
    public static final int STEP = 18;
    public static final int OUTPUT_X = 184;
    public static final int INVENTORY_X = 8;
    public static final int INVENTORY_Y = 144;
    public static final int HOTBAR_Y = 202;
    private static final int COLUMNS = 9;
    private static final int OUTPUT_COLUMNS = 3;
    private static final int INVENTORY_START = FabricatorBlockEntity.OUTPUT_SLOTS;
    private static final int INVENTORY_END = INVENTORY_START + 27 + COLUMNS;
    /** How far past their own reach a player may stand: Sable's check, so it works on a ship too, whose blocks sit far off in a plot. */
    private static final double REACH = 4.0;

    private final BlockPos pos;
    private final ContainerData data;
    /** On the server, the block it was opened on: a new Fabricator put in the same place is not this one, and its slots are not these. */
    @javax.annotation.Nullable
    private final FabricatorBlockEntity fabricator;

    /** On the client: the slots and numbers arrive from the server. */
    public FabricatorMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, new ItemStackHandler(FabricatorBlockEntity.OUTPUT_SLOTS), new SimpleContainerData(DATA), buffer.readBlockPos(), null);
    }

    /** On the server, for {@code fabricator}. */
    public FabricatorMenu(int id, Inventory inventory, FabricatorBlockEntity fabricator) {
        this(id, inventory, fabricator.output(), fabricator.menuData(), fabricator.getBlockPos(), fabricator);
    }

    private FabricatorMenu(int id, Inventory inventory, IItemHandler output, ContainerData data, BlockPos pos, @javax.annotation.Nullable FabricatorBlockEntity fabricator) {
        super(ModMenus.FABRICATOR.get(), id);
        this.pos = pos;
        this.data = data;
        this.fabricator = fabricator;
        for (int slot = 0; slot < FabricatorBlockEntity.OUTPUT_SLOTS; slot++) {
            addSlot(new TakeOnly(output, slot, OUTPUT_X + (slot % OUTPUT_COLUMNS) * STEP, INVENTORY_Y + (slot / OUTPUT_COLUMNS) * STEP));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < COLUMNS; col++) {
                addSlot(new Slot(inventory, COLUMNS + row * COLUMNS + col, INVENTORY_X + col * STEP, INVENTORY_Y + row * STEP));
            }
        }
        for (int col = 0; col < COLUMNS; col++) {
            addSlot(new Slot(inventory, col, INVENTORY_X + col * STEP, HOTBAR_Y));
        }
        addDataSlots(data);
    }

    /**
     * An output slot: a player takes from it and puts nothing in. A shift-click changes its stack in place, and this writes it back through
     * the handler, so the block saves it and a job waiting for room sees the room.
     */
    private static final class TakeOnly extends SlotItemHandler {
        TakeOnly(IItemHandler handler, int index, int x, int y) {
            super(handler, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public void setChanged() {
            if (getItemHandler() instanceof net.neoforged.neoforge.items.IItemHandlerModifiable handler) {
                handler.setStackInSlot(getSlotIndex(), getItem());
            }
            super.setChanged();
        }
    }

    public BlockPos pos() {
        return pos;
    }

    public int value(int index) {
        return data.get(index);
    }

    /** A click with shift sends what was made to the inventory; nothing goes the other way. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (index >= INVENTORY_START || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (!moveItemStackTo(stack, INVENTORY_START, INVENTORY_END, true)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, stack);
        return original;
    }

    /** Open while the very block it was opened on is still there, and in reach. */
    @Override
    public boolean stillValid(Player player) {
        boolean there = fabricator == null ? player.level().getBlockEntity(pos) instanceof FabricatorBlockEntity
                : player.level().getBlockEntity(pos) == fabricator && !fabricator.isRemoved();
        return there && player.canInteractWithBlock(pos, REACH);
    }
}
