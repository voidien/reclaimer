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
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * The Monolith's screen: its state in a few lines, and its slots, which a player can empty and nothing can fill.
 *
 * <p>Opened from afar ({@link com.voidreclaimer.link.FarMenus}) it is the Monolith's controls only: its numbers (sent as the menu's data,
 * so a far client with no copy of the block reads them), its tributes and archive shown but taking no click, no body inventory, and the
 * Climate Shield's button, which acts on the Monolith's own world.
 */
public class MonolithMenu extends AbstractContainerMenu implements com.voidreclaimer.api.link.FarScreenMenu {
    public static final int POWER = 0;
    public static final int TRUST = 1;
    public static final int HOUSES = 2;
    public static final int HOUSES_ALLOWED = 3;
    public static final int VILLAGERS = 4;
    public static final int SHIELD_READY = 5;
    public static final int ARCHIVE_PERCENT = 6;
    public static final int ARCHIVE_STATE = 7;
    public static final int LOGS_READ = 8;
    public static final int LOGS_ALL = 9;
    public static final int SHARDS = 10;
    /** 1 while it is lit (powered and running), for the screen's status strip. */
    public static final int LIT = 11;
    public static final int DATA = 12;
    /** The button that raises the Climate Shield, once all four pylons are full. */
    public static final int RAISE_SHIELD = 0;
    public static final int SLOT_X = 8;
    /** The row of its own that Raise the Shield's button keeps, under the lines of text, so every slot sits a row lower (UI 4.6d). */
    public static final int SHIELD_ROW_Y = 72;
    /**
     * The tributes, in OUTPUT under its header, and the inventory below (the UI redo's machine standard, plan step 4: the status strip on
     * top, the village's lines and the archive's shard slot in the middle, the tributes the output); only the slots' places changed.
     */
    public static final int TRIBUTES_Y = 111;
    public static final int INVENTORY_Y = 136;
    public static final int HOTBAR_Y = 194;
    public static final int ARCHIVE_X = 152;
    public static final int ARCHIVE_Y = 52;
    /**
     * How far past their own reach a player may stand: a screen can be opened from any stone of the shape, so this is about its height,
     * not an arm's length. Sable's check, so it works on a ship too, whose blocks sit far off in a plot.
     */
    private static final double REACH = 40.0;
    private static final int STEP = 18;
    private static final int COLUMNS = 9;
    private static final int INVENTORY_END = MonolithBlockEntity.SLOTS + 27 + COLUMNS;
    /** The archive's slot comes after the inventory, so a tribute's index is what it always was. From afar there is no inventory: it follows the tributes. */
    private static final int ARCHIVE_SLOT = INVENTORY_END;

    private final BlockPos pos;
    private final ContainerData data;
    /** On the server, the Monolith it was opened on: a new one put in the same place is not this one, and its slots are not these. */
    @javax.annotation.Nullable
    private final MonolithBlockEntity monolith;
    /** How it was opened from afar, or null when by hand at the block. */
    @javax.annotation.Nullable
    private final com.voidreclaimer.link.FarMenus.Check far;

    /** On the client: the slots and numbers arrive from the server. */
    public MonolithMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, new ItemStackHandler(MonolithBlockEntity.SLOTS), new ItemStackHandler(1), new SimpleContainerData(DATA), buffer.readBlockPos(), null,
                com.voidreclaimer.link.FarMenus.read(buffer));
    }

    /** On the server, for {@code monolith}. */
    public MonolithMenu(int id, Inventory inventory, MonolithBlockEntity monolith) {
        this(id, inventory, monolith.tributes(), monolith.archive(), monolith.menuData(), monolith.getBlockPos(), monolith,
                com.voidreclaimer.link.FarMenus.opening(inventory.player));
    }

    private MonolithMenu(int id, Inventory inventory, IItemHandler tributes, IItemHandler archive, ContainerData data, BlockPos pos,
                         @javax.annotation.Nullable MonolithBlockEntity monolith, @javax.annotation.Nullable com.voidreclaimer.link.FarMenus.Check far) {
        super(ModMenus.MONOLITH.get(), id);
        this.pos = pos;
        this.monolith = monolith;
        this.data = data;
        this.far = far;
        for (int slot = 0; slot < MonolithBlockEntity.SLOTS; slot++) {
            addSlot(new SavingSlot(tributes, slot, SLOT_X + slot * STEP, TRIBUTES_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }
        // From afar the body's own slots are not offered: nothing goes to or from it.
        if (far == null) {
            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < COLUMNS; col++) {
                    addSlot(new Slot(inventory, COLUMNS + row * COLUMNS + col, SLOT_X + col * STEP, INVENTORY_Y + row * STEP));
                }
            }
            for (int col = 0; col < COLUMNS; col++) {
                addSlot(new Slot(inventory, col, SLOT_X + col * STEP, HOTBAR_Y));
            }
        }
        addSlot(new SavingSlot(archive, 0, ARCHIVE_X, ARCHIVE_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(com.voidreclaimer.registry.ModTags.ARCHIVE_ITEMS);
            }
        });
        addDataSlots(data);
    }

    /**
     * A shift-click changes a slot's stack in place and then calls {@code setChanged}, which on a plain {@link SlotItemHandler} goes nowhere, so the
     * block entity never hears of it. Lit, it saves anyway as it draws power. Dark, the change would be lost at the next save: shards gone, or a stack
     * taken out twice. This writes the stack back through the handler, which marks the block entity.
     */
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

    @javax.annotation.Nullable
    @Override
    public com.voidreclaimer.link.FarMenus.Check far() {
        return far;
    }

    /** The Shield is raised in the Monolith's own world, which from afar is not the player's; a menu with no block (a test's) uses the player's. */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        net.minecraft.world.level.Level world = monolith != null && monolith.getLevel() != null ? monolith.getLevel() : player.level();
        return id == RAISE_SHIELD && world instanceof net.minecraft.server.level.ServerLevel level && com.voidreclaimer.shield.Pylons.raiseBy(level, player);
    }

    /** From afar a slot takes no click of any kind: tributes and the archive are shown, and wait for a hand at the Monolith. */
    @Override
    public void clicked(int slot, int button, net.minecraft.world.inventory.ClickType type, Player player) {
        if (far == null) {
            super.clicked(slot, button, type, player);
        }
    }

    public int value(int index) {
        return data.get(index);
    }

    /** A click with shift takes a tribute or what's in the archive, and sends a Data Core or shards to the archive. */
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
        boolean toArchive = index >= MonolithBlockEntity.SLOTS && index < INVENTORY_END;
        if (toArchive && !stack.is(com.voidreclaimer.registry.ModTags.ARCHIVE_ITEMS)) {
            return ItemStack.EMPTY;
        }
        ItemStack original = stack.copy();
        boolean moved = toArchive ? moveItemStackTo(stack, ARCHIVE_SLOT, ARCHIVE_SLOT + 1, false) : moveItemStackTo(stack, MonolithBlockEntity.SLOTS, INVENTORY_END, true);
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
        if (far != null) {
            return far.stillValid(player, found -> monolith != null && found == monolith && !monolith.isRemoved());
        }
        boolean there = monolith == null ? player.level().getBlockEntity(pos) instanceof MonolithBlockEntity
                : player.level().getBlockEntity(pos) == monolith && !monolith.isRemoved();
        return there && player.canInteractWithBlock(pos, REACH);
    }
}
