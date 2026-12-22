package com.voidreclaimer.body.runner;

import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.registry.ModMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * A fitted Runner's screen: its two filter slots over the inventory, and why the bot stands still. A slot takes a plain item as a picture,
 * which costs nothing and gives nothing back, and one of Create's filter items as the real item ({@link RunnerFilters}). Every click on them
 * is worked out here on both sides, and on the server a filter is on the pack before it leaves the hand.
 */
public class RunnerMenu extends AbstractContainerMenu {
    public static final int FILTER_X = 12;
    public static final int FILTER_Y = 34;
    public static final int FILTER_STEP = 24;
    public static final int SLOT_X = 8;
    public static final int INVENTORY_Y = 116;
    public static final int HOTBAR_Y = 174;
    private static final int STEP = 18;
    private static final int COLUMNS = 9;
    private static final int INVENTORY_END = RunnerFilters.SLOTS + 27 + COLUMNS;

    private final String socket;
    private final Player player;
    private final Container filters;
    private final DataSlot status = DataSlot.standalone();

    /** On the client: the filters arrive from the server, and the trip is read from the synced body. */
    public RunnerMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, buffer.readUtf());
    }

    public RunnerMenu(int id, Inventory inventory, String socket) {
        super(ModMenus.RUNNER.get(), id);
        this.socket = socket;
        this.player = inventory.player;
        this.filters = new SimpleContainer(RunnerFilters.SLOTS);
        RunnerFilters now = Runners.filters(Bodies.data(player).section(socket));
        for (int slot = 0; slot < RunnerFilters.SLOTS; slot++) {
            filters.setItem(slot, now.in(slot));
            addSlot(new FilterSlot(filters, slot, FILTER_X, FILTER_Y + slot * FILTER_STEP));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < COLUMNS; col++) {
                addSlot(new Slot(inventory, COLUMNS + row * COLUMNS + col, SLOT_X + col * STEP, INVENTORY_Y + row * STEP));
            }
        }
        for (int col = 0; col < COLUMNS; col++) {
            addSlot(new Slot(inventory, col, SLOT_X + col * STEP, HOTBAR_Y));
        }
        addDataSlot(status);
        readStatus();
    }

    /** Opens the screen of the Runner in {@code socket} of the player's body; nothing when there is none. */
    public static void open(ServerPlayer player, String socket) {
        ItemStack pack = Bodies.data(player).section(socket);
        if (pack.has(com.voidreclaimer.registry.ModDataComponents.RUNNER.get())) {
            player.openMenu(provider(socket, pack.getHoverName()));
        }
    }

    /** What opens the screen of the Runner in {@code socket}, and tells the client's menu which socket that is. */
    public static MenuProvider provider(String socket, Component title) {
        return new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return title;
            }

            @Override
            public AbstractContainerMenu createMenu(int id, Inventory inventory, Player who) {
                return new RunnerMenu(id, inventory, socket);
            }

            @Override
            public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
                buffer.writeUtf(socket);
            }
        };
    }

    /** Vanilla's own ways in and out are shut: only {@link #clicked} sets a filter. */
    private static final class FilterSlot extends Slot {
        FilterSlot(Container container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }

    public Player player() {
        return player;
    }

    public String socket() {
        return socket;
    }

    /** Why the bot is in its cradle, as the server last looked. */
    public RunnerStatus status() {
        return RunnerStatus.of(status.get());
    }

    private void readStatus() {
        if (player instanceof ServerPlayer server) {
            status.set(Runners.status(server).ordinal());
        }
    }

    @Override
    public void broadcastChanges() {
        readStatus();
        super.broadcastChanges();
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (slot < 0 || slot >= RunnerFilters.SLOTS || type == ClickType.QUICK_CRAFT) {
            super.clicked(slot, button, type, player);
        } else if (stillValid(player)) {
            if (type == ClickType.PICKUP) {
                click(slot);
            } else if (type == ClickType.QUICK_MOVE) {
                clear(slot);
            }
        }
    }

    /** A click with the cursor's stack: a filter item goes in, or changes places with the one there; a plain item leaves its picture; an empty cursor takes out. */
    private void click(int slot) {
        ItemStack held = getCarried();
        ItemStack there = filters.getItem(slot);
        boolean real = RunnerFilters.isFilterItem(there);
        if (RunnerFilters.isFilterItem(held)) {
            if (real && held.getCount() > 1) {
                return;
            }
            if (set(slot, held)) {
                if (real) {
                    setCarried(there.copy());
                } else {
                    held.shrink(1);
                }
            }
        } else if (held.isEmpty()) {
            if (set(slot, ItemStack.EMPTY) && real) {
                setCarried(there.copy());
            }
        } else if (!real) {
            set(slot, held);
        }
    }

    /** A shift-click empties the slot: a picture goes, and a filter item into the inventory, if that has room. */
    private void clear(int slot) {
        ItemStack there = filters.getItem(slot).copy();
        if (!RunnerFilters.isFilterItem(there)) {
            set(slot, ItemStack.EMPTY);
        } else if (RunnerPockets.room(player.getInventory(), there) > 0 && set(slot, ItemStack.EMPTY)) {
            RunnerPockets.put(player.getInventory(), there);
        }
    }

    /** Sets a filter, on the pack first. False, with nothing changed, when the pack has gone from its socket. */
    private boolean set(int slot, ItemStack filter) {
        ItemStack one = filter.copyWithCount(1);
        if (player instanceof ServerPlayer server && !Runners.setFilter(server, socket, slot, one)) {
            return false;
        }
        filters.setItem(slot, one);
        return true;
    }

    /** A shift-click on a filter item in the inventory puts one in the first empty slot; nothing else moves. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < RunnerFilters.SLOTS || index >= INVENTORY_END) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slots.get(index).getItem();
        for (int slot = 0; slot < RunnerFilters.SLOTS && RunnerFilters.isFilterItem(stack); slot++) {
            if (filters.getItem(slot).isEmpty()) {
                if (set(slot, stack)) {
                    stack.shrink(1);
                    slots.get(index).setChanged();
                }
                break;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return !(slot instanceof FilterSlot) && super.canDragTo(slot);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return !(slot instanceof FilterSlot) && super.canTakeItemForPickAll(stack, slot);
    }

    /** The pack is still where it was and its filters are the ones shown: taken off, swapped or set elsewhere, the screen closes. */
    @Override
    public boolean stillValid(Player player) {
        ItemStack pack = Bodies.data(player).section(socket);
        if (!pack.has(com.voidreclaimer.registry.ModDataComponents.RUNNER.get())) {
            return false;
        }
        return player.level().isClientSide || Runners.filters(pack).equals(new RunnerFilters(filters.getItem(RunnerFilters.BRING), filters.getItem(RunnerFilters.SEND_HOME)));
    }
}
