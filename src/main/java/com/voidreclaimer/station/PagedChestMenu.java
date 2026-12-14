package com.voidreclaimer.station;

import com.voidreclaimer.link.FarMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * The screen of a chest that grows with its station, a page of {@link #PAGE_SLOTS} slots at a time, since it grows to far more slots
 * than a screen holds (the owner's answers of 2026-11-06 and 2026-11-12): the Station Anchor's ({@link StationAnchorMenu}) and the
 * Station Core's ({@link StationCoreMenu}). The menu's slots are always the same {@link #PAGE_SLOTS}; on the server they look into
 * the chest at the page this player is on ({@link Page}), and turning the page makes the server send what the slots now show. A slot
 * past the chest's open slots is closed: it takes nothing, and is hidden unless it still holds something from when the station was
 * bigger.
 *
 * <p>Opened from afar ({@link FarMenus}) it is a view of the chest and its controls: no body slots, no slot click, no shift-click; the
 * page buttons and a menu's own still work.
 */
public abstract class PagedChestMenu extends AbstractContainerMenu implements com.voidreclaimer.api.link.FarScreenMenu {
    /** The block entity whose chest a menu shows. */
    public interface Host {
        /** Every slot the chest can ever have, open or closed. */
        IItemHandlerModifiable chest();

        /** How many of the chest's slots are open now. */
        int chestSlots();

        /** One more than the last slot that holds anything. */
        int chestFilled();

        boolean isRemoved();

        BlockPos getBlockPos();
    }

    public static final int COLUMNS = 9;
    public static final int ROWS = 3;
    public static final int PAGE_SLOTS = COLUMNS * ROWS;
    /** The numbers the client gets. */
    public static final int PAGE = 0;
    /** How many of the chest's slots are open. */
    public static final int OPEN = 1;
    /** How many pages there are: enough for the open slots and for anything a closed slot still holds. */
    public static final int PAGES = 2;
    /** How many numbers the paging takes; a menu's own numbers follow ({@link #extra}). */
    public static final int PAGED_DATA = 3;
    /** The buttons. */
    public static final int PREVIOUS = 0;
    public static final int NEXT = 1;
    public static final int SLOT_X = 8;
    public static final int STEP = 18;
    private static final int INVENTORY_END = PAGE_SLOTS + 36;
    /** How far past their own reach a player may stand: Sable's check, so it works on a ship too. */
    private static final double REACH = 4.0;

    private final BlockPos pos;
    private final ContainerData data;
    /** On the server, the block entity it was opened on. */
    @javax.annotation.Nullable
    private final Host host;
    /** How it was opened from afar, or null when by hand. */
    @javax.annotation.Nullable
    private final FarMenus.Check far;
    /** On the server, the page this player is on. */
    private int page;
    /** Who has the menu open. */
    private final net.minecraft.world.entity.player.Player viewer;
    /** On the server, the station's shared list as last sent to the viewer; null before the first. */
    @javax.annotation.Nullable
    private com.voidreclaimer.network.StationSharesPayload sentShares;
    /** On the client, the station's shared list as last told; empty, and no panel, until then. */
    private com.voidreclaimer.network.StationSharesPayload shares = new com.voidreclaimer.network.StationSharesPayload(BlockPos.ZERO, false,
            java.util.Optional.empty(), java.util.List.of());

    /**
     * @param host        on the server, whose chest it is; null on the client, where the slots and numbers arrive from the server
     * @param far         how it was opened from afar ({@link FarMenus#opening} on the server, {@link FarMenus#read} on the client), or null
     * @param dataCount   how many numbers the client gets: {@link #PAGED_DATA} and the menu's own
     * @param chestY      where the page's first row is on the screen, then the inventory's and the hotbar's
     */
    protected PagedChestMenu(MenuType<?> type, int id, Inventory inventory, BlockPos pos, @javax.annotation.Nullable Host host,
            @javax.annotation.Nullable FarMenus.Check far, int dataCount, int chestY, int inventoryY, int hotbarY) {
        super(type, id);
        this.pos = pos;
        this.host = host;
        this.viewer = inventory.player;
        this.far = far;
        this.data = host == null ? new SimpleContainerData(dataCount) : new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case PAGE -> page();
                    case OPEN -> host.chestSlots();
                    case PAGES -> pages(host.chestSlots(), host.chestFilled());
                    default -> extra(index);
                };
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return dataCount;
            }
        };
        IItemHandlerModifiable shown = host == null ? new ItemStackHandler(PAGE_SLOTS) : new Page();
        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < COLUMNS; col++) {
                addSlot(new ChestSlot(shown, row * COLUMNS + col, SLOT_X + col * STEP, chestY + row * STEP));
            }
        }
        // From afar the body's own slots are not offered: nothing goes to or from it.
        if (far == null) {
            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < COLUMNS; col++) {
                    addSlot(new Slot(inventory, COLUMNS + row * COLUMNS + col, SLOT_X + col * STEP, inventoryY + row * STEP));
                }
            }
            for (int col = 0; col < COLUMNS; col++) {
                addSlot(new Slot(inventory, col, SLOT_X + col * STEP, hotbarY));
            }
        }
        addDataSlots(data);
    }

    /** On the server, one of the menu's own numbers, from {@link #PAGED_DATA} on. Not asked while the menu is being made. */
    protected int extra(int index) {
        return 0;
    }

    /** One of the numbers the client gets. */
    protected final int number(int index) {
        return data.get(index);
    }

    /** Whether {@code found}, the block entity at the menu's place, is the kind this menu opens on: asked on the client. */
    protected abstract boolean opensOn(@javax.annotation.Nullable BlockEntity found);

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
        return host == null ? data.get(PAGE) : page;
    }

    /** On the server, between clicks: never past the last page, should the chest have shrunk or its last page emptied. */
    private void settlePage() {
        if (host != null) {
            page = Math.max(0, Math.min(page, pages(host.chestSlots(), host.chestFilled()) - 1));
        }
    }

    /** The server sends what changed after every click and every tick: the page settles here, before the slots are compared. */
    @Override
    public void broadcastChanges() {
        settlePage();
        super.broadcastChanges();
        sendShares();
    }

    /**
     * On the server, tells the viewer of a station's heart who its marker is shared with, when the screen opens and when the list, or
     * whether they may edit it, changes ({@link com.voidreclaimer.station.StationShares}): names only to its builder or an operator.
     */
    private void sendShares() {
        if (!(host instanceof com.voidreclaimer.station.StationHeart heart) || !(viewer instanceof net.minecraft.server.level.ServerPlayer player)) {
            return;
        }
        boolean mayEdit = com.voidreclaimer.station.StationShares.mayEdit(player, heart.owner());
        java.util.List<java.util.UUID> ids = mayEdit ? heart.sharedWith() : java.util.List.of();
        if (sentShares != null && sentShares.mayEdit() == mayEdit && sentShares.builder().equals(java.util.Optional.ofNullable(heart.owner()))
                && sentShares.shared().stream().map(com.voidreclaimer.network.StationSharesPayload.Named::id).toList()
                        .equals(ids.size() > com.voidreclaimer.network.StationSharesPayload.MOST ? ids.subList(0, com.voidreclaimer.network.StationSharesPayload.MOST) : ids)) {
            return;
        }
        sentShares = new com.voidreclaimer.network.StationSharesPayload(pos, mayEdit, java.util.Optional.ofNullable(heart.owner()), ids.stream()
                .map(id -> new com.voidreclaimer.network.StationSharesPayload.Named(id, com.voidreclaimer.station.StationShares.name(player.server, id))).toList());
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, sentShares);
    }

    /** On the client, who the station's marker is shared with, as the server last told: see {@link #sendShares}. */
    public com.voidreclaimer.network.StationSharesPayload shares() {
        return shares;
    }

    /** On the client, from the server. */
    public void setShares(com.voidreclaimer.network.StationSharesPayload shares) {
        this.shares = shares;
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

    /** The block entity whose chest it shows, on the server; null on the client. */
    @javax.annotation.Nullable
    public Host host() {
        return host;
    }

    @javax.annotation.Nullable
    @Override
    public FarMenus.Check far() {
        return far;
    }

    /** Whether slot {@code slot} of the page shown is one of the chest's open slots. */
    public boolean open(int slot) {
        return chestSlot(page(), slot) < openSlots();
    }

    /** The server's view of one page of the chest; a slot past the chest's end is empty and takes nothing. */
    private final class Page implements IItemHandlerModifiable {
        private int at(int slot) {
            return chestSlot(page(), slot);
        }

        private boolean real(int slot) {
            return slot >= 0 && slot < PAGE_SLOTS && at(slot) < host.chest().getSlots();
        }

        @Override
        public int getSlots() {
            return PAGE_SLOTS;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return real(slot) ? host.chest().getStackInSlot(at(slot)) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return real(slot) ? host.chest().insertItem(at(slot), stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return real(slot) ? host.chest().extractItem(at(slot), amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return real(slot) ? host.chest().getSlotLimit(at(slot)) : 0;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return real(slot) && host.chest().isItemValid(at(slot), stack);
        }

        @Override
        public void setStackInSlot(int slot, ItemStack stack) {
            if (real(slot)) {
                host.chest().setStackInSlot(at(slot), stack);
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

    /** The page buttons; a menu with buttons of its own answers those first. */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (host == null || host.isRemoved() || (id != PREVIOUS && id != NEXT)) {
            return false;
        }
        settlePage();
        page = pageAfter(page, pages(host.chestSlots(), host.chestFilled()), id);
        return true;
    }

    /** A click with shift sends a stack into the page's open slots, then into the chest's other open slots, or back to the inventory. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (far != null) {
            return ItemStack.EMPTY;
        }
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = index >= PAGE_SLOTS ? moveItemStackTo(stack, 0, PAGE_SLOTS, false) : moveItemStackTo(stack, PAGE_SLOTS, INVENTORY_END, true);
        if (index >= PAGE_SLOTS && !stack.isEmpty() && host != null) {
            // What the page shown has no room for goes to the chest's other open slots, as a pipe's would: a closed slot refuses it.
            // A copy goes in: the handler keeps the very stack it is given, and this one is the slot's, cut down below.
            ItemStack rest = ItemHandlerHelper.insertItemStacked(host.chest(), stack.copy(), false);
            if (rest.getCount() < stack.getCount()) {
                stack.setCount(rest.getCount());
                moved = true;
            }
        }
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

    /** From afar a slot takes no click of any kind: no item moves, by hand, by key or by drag. */
    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (far == null) {
            super.clicked(slot, button, type, player);
        }
    }

    @Override
    public boolean stillValid(Player player) {
        if (far != null) {
            return far.stillValid(player, found -> host != null && found == host && !host.isRemoved());
        }
        BlockEntity found = player.level().getBlockEntity(pos);
        boolean there = host == null ? opensOn(found) : found == host && !host.isRemoved();
        return there && player.canInteractWithBlock(pos, REACH);
    }
}
