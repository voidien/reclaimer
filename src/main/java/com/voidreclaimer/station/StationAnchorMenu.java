package com.voidreclaimer.station;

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
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * A Station Anchor's screen: its chest, a page of {@link #PAGE_SLOTS} slots at a time, since the chest grows with the station to far
 * more slots than a screen holds (the owner's answer of 2026-11-06). The menu's slots are always the same {@link #PAGE_SLOTS}; on the
 * server they look into the chest at the page this player is on ({@link Page}), and turning the page makes the server send what the
 * slots now show. A slot past the chest's open slots is closed: it takes nothing, and is hidden unless it still holds something from
 * when the station was bigger.
 */
public class StationAnchorMenu extends AbstractContainerMenu {
    public static final int COLUMNS = 9;
    public static final int ROWS = 3;
    public static final int PAGE_SLOTS = COLUMNS * ROWS;
    /** The numbers the client gets. */
    public static final int PAGE = 0;
    /** How many of the chest's slots are open. */
    public static final int OPEN = 1;
    /** How many pages there are: enough for the open slots and for anything a closed slot still holds. */
    public static final int PAGES = 2;
    public static final int DATA = 3;
    /** The buttons. */
    public static final int PREVIOUS = 0;
    public static final int NEXT = 1;
    public static final int SLOT_X = 8;
    public static final int CHEST_Y = 30;
    public static final int INVENTORY_Y = 98;
    public static final int HOTBAR_Y = 156;
    public static final int STEP = 18;
    private static final int INVENTORY_END = PAGE_SLOTS + 36;
    /** How far past their own reach a player may stand: Sable's check, so it works on a ship too. */
    private static final double REACH = 4.0;

    private final BlockPos pos;
    private final ContainerData data;
    /** On the server, the Anchor it was opened on. */
    @javax.annotation.Nullable
    private final StationAnchorBlockEntity anchor;
    /** On the server, the page this player is on. */
    private int page;

    /** On the client: the slots and numbers arrive from the server. */
    public StationAnchorMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, buffer.readBlockPos(), null);
    }

    /** On the server, for {@code anchor}. */
    public StationAnchorMenu(int id, Inventory inventory, StationAnchorBlockEntity anchor) {
        this(id, inventory, anchor.getBlockPos(), anchor);
    }

    private StationAnchorMenu(int id, Inventory inventory, BlockPos pos, @javax.annotation.Nullable StationAnchorBlockEntity anchor) {
        super(ModMenus.STATION_ANCHOR.get(), id);
        this.pos = pos;
        this.anchor = anchor;
        this.data = anchor == null ? new SimpleContainerData(DATA) : new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case PAGE -> page();
                    case OPEN -> anchor.chestSlots();
                    case PAGES -> pages(anchor.chestSlots(), anchor.chestFilled());
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return DATA;
            }
        };
        IItemHandlerModifiable shown = anchor == null ? new ItemStackHandler(PAGE_SLOTS) : new Page();
        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < COLUMNS; col++) {
                addSlot(new ChestSlot(shown, row * COLUMNS + col, SLOT_X + col * STEP, CHEST_Y + row * STEP));
            }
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

    /** Pages for a chest with {@code open} slots open whose last filled slot is before {@code filled}: at least one. */
    public static int pages(int open, int filled) {
        return Math.max(1, (Math.max(open, filled) + PAGE_SLOTS - 1) / PAGE_SLOTS);
    }

    /** The chest slot that slot {@code slot} of page {@code page} shows. */
    public static int chestSlot(int page, int slot) {
        return page * PAGE_SLOTS + slot;
    }

    /** The page a press of {@code button} leads to from {@code page} of {@code pages}; the same page for any other button or at an end. */
    public static int pageAfter(int page, int pages, int button) {
        int next = button == PREVIOUS ? page - 1 : button == NEXT ? page + 1 : page;
        return Math.max(0, Math.min(next, Math.max(1, pages) - 1));
    }

    /**
     * The page shown. On the server it changes only between clicks ({@link #settlePage}): one click may empty the last page, and the
     * slots must go on meaning the same chest slots until that click is over, or its last write lands on another page's slot.
     */
    public int page() {
        return anchor == null ? data.get(PAGE) : page;
    }

    /** On the server, between clicks: never past the last page, should the chest have shrunk or its last page emptied. */
    private void settlePage() {
        if (anchor != null) {
            page = Math.max(0, Math.min(page, pages(anchor.chestSlots(), anchor.chestFilled()) - 1));
        }
    }

    /** The server sends what changed after every click and every tick: the page settles here, before the slots are compared. */
    @Override
    public void broadcastChanges() {
        settlePage();
        super.broadcastChanges();
    }

    public int pages() {
        return Math.max(1, data.get(PAGES));
    }

    public int openSlots() {
        return data.get(OPEN);
    }

    public BlockPos pos() {
        return pos;
    }

    /** Whether slot {@code slot} of the page shown is one of the chest's open slots. */
    public boolean open(int slot) {
        return chestSlot(page(), slot) < openSlots();
    }

    /** The server's view of one page of the Anchor's chest; a slot past the chest's end is empty and takes nothing. */
    private final class Page implements IItemHandlerModifiable {
        private int at(int slot) {
            return chestSlot(page(), slot);
        }

        private boolean real(int slot) {
            return slot >= 0 && slot < PAGE_SLOTS && at(slot) < anchor.chest().getSlots();
        }

        @Override
        public int getSlots() {
            return PAGE_SLOTS;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return real(slot) ? anchor.chest().getStackInSlot(at(slot)) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return real(slot) ? anchor.chest().insertItem(at(slot), stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return real(slot) ? anchor.chest().extractItem(at(slot), amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return real(slot) ? anchor.chest().getSlotLimit(at(slot)) : 0;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return real(slot) && anchor.chest().isItemValid(at(slot), stack);
        }

        @Override
        public void setStackInSlot(int slot, ItemStack stack) {
            if (real(slot)) {
                anchor.chest().setStackInSlot(at(slot), stack);
            }
        }
    }

    /** A slot of the page: closed past the chest's open slots, where it only gives up what it holds. */
    private final class ChestSlot extends SlotItemHandler {
        ChestSlot(IItemHandlerModifiable handler, int index, int x, int y) {
            super(handler, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return open(getSlotIndex()) && super.mayPlace(stack);
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return open(getSlotIndex()) ? super.getMaxStackSize(stack) : 0;
        }

        /** Hidden when closed and empty; a closed slot that still holds something shows, so it can be emptied. */
        @Override
        public boolean isActive() {
            return open(getSlotIndex()) || hasItem();
        }

        /** A shift-click changes a slot in place, and this writes it back through its handler, so the block entity saves what happened. */
        @Override
        public void setChanged() {
            ((IItemHandlerModifiable) getItemHandler()).setStackInSlot(getSlotIndex(), getItem());
            super.setChanged();
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (anchor == null || anchor.isRemoved() || (id != PREVIOUS && id != NEXT)) {
            return false;
        }
        settlePage();
        page = pageAfter(page, pages(anchor.chestSlots(), anchor.chestFilled()), id);
        return true;
    }

    /** A click with shift sends a stack into the page's open slots, or back to the inventory. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = index >= PAGE_SLOTS ? moveItemStackTo(stack, 0, PAGE_SLOTS, false) : moveItemStackTo(stack, PAGE_SLOTS, INVENTORY_END, true);
        if (!moved) {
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
        boolean there = anchor == null ? player.level().getBlockEntity(pos) instanceof StationAnchorBlockEntity
                : player.level().getBlockEntity(pos) == anchor && !anchor.isRemoved();
        return there && player.canInteractWithBlock(pos, REACH);
    }
}
