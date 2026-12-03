package com.voidreclaimer.probe;

import com.voidreclaimer.link.FarMenus;
import com.voidreclaimer.registry.ModMenus;
import com.voidreclaimer.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * A Probe Launcher's slots and numbers. Opened from afar ({@link FarMenus}) it is controls only: no player inventory, no slot clicks, and
 * the launcher is the one it was opened on, wherever that is.
 */
public class ProbeMenu extends AbstractContainerMenu implements com.voidreclaimer.api.link.FarScreenMenu {
    public static final int ENERGY_PERCENT = 0;
    public static final int SPEED = 1;
    public static final int RANGE = 2;
    /** 0 when it can fire, or one more than its reason's place in {@link ProbeLauncherBlockEntity#WHY_NOT}. */
    public static final int STATUS = 3;
    public static final int FLIGHT_SECONDS = 4;
    public static final int BLIND = 5;
    public static final int COMPASS = 6;
    public static final int ELEVATION = 7;
    public static final int DATA = 8;
    public static final int FIRE = 0;
    public static final int TOGGLE_BLIND = 1;
    public static final int MAP = 2;
    public static final int SLOT_X = 8;
    /** The player's inventory and hotbar, centred in the panel: it is 6 px wider than a chest's for the aim boxes (L146). */
    public static final int INVENTORY_X = 11;
    /**
     * The payload and casing, then the coils' two rows, in INPUT under the screen's status strip (the UI redo's machine standard, plan
     * step 4: the strip on top, INPUT at the left, the aim under them, the inventory below); only where they stand changed, not their order.
     */
    public static final int PAYLOAD_Y = 34;
    public static final int COILS_Y = 52;
    /** The X, Y and Z boxes, in the aim pane under the stats. */
    public static final int AIM_Y = 129;
    public static final int INVENTORY_Y = 152;
    public static final int HOTBAR_Y = 210;
    public static final int STEP = 18;
    private static final int COLUMNS = 9;
    public static final int COIL_ROWS = 2;
    public static final int COIL_COLUMNS = ProbeLauncherBlockEntity.COIL_SLOTS / COIL_ROWS;
    /** Where the menu's slots start: the payload, the casing, then the coils. {@code /vrphoto screen probe} fills them. */
    public static final int PAYLOAD_SLOT = 0;
    public static final int CASING_SLOT = 1;
    public static final int COILS_START = 2;
    private static final int INVENTORY_START = COILS_START + ProbeLauncherBlockEntity.COIL_SLOTS;
    private static final int INVENTORY_END = INVENTORY_START + 27 + COLUMNS;
    /** How far past their own reach a player may stand: Sable's check, so it works on a ship too, whose blocks sit far off in a plot. */
    private static final double REACH = 4.0;

    private final BlockPos pos;
    private final ContainerData data;
    /** On the server, the launcher it was opened on: a new one put in the same place is not this one, and its slots are not these. */
    @javax.annotation.Nullable
    private final ProbeLauncherBlockEntity launcher;
    /** How it was opened from afar, or null when by hand. */
    @javax.annotation.Nullable
    private final FarMenus.Check far;

    /** On the client: the slots and numbers arrive from the server. */
    public ProbeMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, new ItemStackHandler(1), new ItemStackHandler(1), new ItemStackHandler(ProbeLauncherBlockEntity.COIL_SLOTS), new SimpleContainerData(DATA), buffer.readBlockPos(), null,
                FarMenus.read(buffer));
    }

    /** On the server, for {@code launcher}. */
    public ProbeMenu(int id, Inventory inventory, ProbeLauncherBlockEntity launcher) {
        this(id, inventory, launcher.payload(), launcher.casings(), launcher.coils(), launcher.menuData(), launcher.getBlockPos(), launcher,
                FarMenus.opening(inventory.player));
    }

    private ProbeMenu(int id, Inventory inventory, IItemHandler payload, IItemHandler casings, IItemHandler coils, ContainerData data, BlockPos pos,
                      @javax.annotation.Nullable ProbeLauncherBlockEntity launcher, @javax.annotation.Nullable FarMenus.Check far) {
        super(ModMenus.PROBE_LAUNCHER.get(), id);
        this.pos = pos;
        this.data = data;
        this.launcher = launcher;
        this.far = far;
        addSlot(new SavingSlot(payload, 0, SLOT_X, PAYLOAD_Y));
        addSlot(new SavingSlot(casings, 0, SLOT_X + STEP, PAYLOAD_Y));
        for (int row = 0; row < COIL_ROWS; row++) {
            for (int col = 0; col < COIL_COLUMNS; col++) {
                addSlot(new SavingSlot(coils, row * COIL_COLUMNS + col, SLOT_X + col * STEP, COILS_Y + row * STEP));
            }
        }
        // From afar the body's own slots are not offered: nothing goes to or from it.
        if (far == null) {
            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < COLUMNS; col++) {
                    addSlot(new Slot(inventory, COLUMNS + row * COLUMNS + col, INVENTORY_X + col * STEP, INVENTORY_Y + row * STEP));
                }
            }
            for (int col = 0; col < COLUMNS; col++) {
                addSlot(new Slot(inventory, col, INVENTORY_X + col * STEP, HOTBAR_Y));
            }
        }
        addDataSlots(data);
    }

    /** A shift-click changes a slot in place, and this writes it back through its handler, so the block entity saves what happened. */
    private static class SavingSlot extends SlotItemHandler {
        SavingSlot(IItemHandler handler, int index, int x, int y) {
            super(handler, index, x, y);
        }

        @Override
        public void setChanged() {
            if (getItemHandler() instanceof IItemHandlerModifiable handler) {
                handler.setStackInSlot(getSlotIndex(), getItem());
            }
            super.setChanged();
        }
    }

    public int value(int index) {
        return data.get(index);
    }

    public BlockPos pos() {
        return pos;
    }

    /** On the server, the launcher it was opened on, in whichever level that is; on the client, null. */
    @javax.annotation.Nullable
    public ProbeLauncherBlockEntity launcher() {
        return launcher;
    }

    @javax.annotation.Nullable
    @Override
    public FarMenus.Check far() {
        return far;
    }

    /** Through the launcher it was opened on, never the player's level: from afar that may be another dimension. */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (launcher == null || launcher.isRemoved()) {
            return false;
        }
        if (id == FIRE) {
            launcher.fire(player.getUUID());
            return true;
        }
        if (id == MAP && player instanceof ServerPlayer server) {
            ProbeChart.send(server, launcher);
            return true;
        }
        if (id == TOGGLE_BLIND) {
            launcher.setBlind(!launcher.blind());
            return true;
        }
        return false;
    }

    /** A click with shift sends a stack to the slot that takes it, or back to the inventory. */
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
        boolean moved;
        if (index >= INVENTORY_START) {
            moved = stack.is(ModTags.PROBE_PAYLOADS) ? moveItemStackTo(stack, PAYLOAD_SLOT, PAYLOAD_SLOT + 1, false)
                    : stack.is(ModTags.PROBE_CASINGS) ? moveItemStackTo(stack, CASING_SLOT, CASING_SLOT + 1, false)
                    : stack.is(ModTags.LAUNCHER_COILS) && moveItemStackTo(stack, COILS_START, INVENTORY_START, false);
        } else {
            moved = moveItemStackTo(stack, INVENTORY_START, INVENTORY_END, true);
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
            return far.stillValid(player, found -> launcher != null && found == launcher && !launcher.isRemoved());
        }
        boolean there = launcher == null ? player.level().getBlockEntity(pos) instanceof ProbeLauncherBlockEntity
                : player.level().getBlockEntity(pos) == launcher && !launcher.isRemoved();
        return there && player.canInteractWithBlock(pos, REACH);
    }
}
