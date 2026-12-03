package com.voidreclaimer.blackhole;

import com.voidreclaimer.registry.ModMenus;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * A Matter Extractor's screen (black holes Phase 6, step 9b): its {@value MatterExtractorBlockEntity#OUTPUT_SLOTS}-slot output, which a hand
 * takes from and puts nothing in, as a pipe does, above the player's inventory. What it reads (its power, whether it works or what stops
 * it, its dust and what waits) the screen takes from the block entity the client already has ({@code MatterExtractorBlockEntity.addMachineLines},
 * the goggles' lines), so the menu sends only the slots. Opened by hand only: from afar it would show nothing a goggle or its CC peripheral
 * doesn't already say, and taking items through a link is not a thing a far screen does.
 */
public class MatterExtractorMenu extends AbstractContainerMenu {
    /**
     * The output's grid: three by three, in the screen's OUTPUT pane on the right, under its header (the UI redo's machine standard, row
     * n1202k-ui-machine-standard: what a machine makes on the right).
     */
    public static final int GRID_X = 116;
    public static final int GRID_Y = 50;
    public static final int SLOT_X = 8;
    public static final int INVENTORY_Y = 148;
    public static final int HOTBAR_Y = 206;
    private static final int STEP = 18;
    private static final int COLUMNS = 9;
    private static final int OUTPUT = MatterExtractorBlockEntity.OUTPUT_SLOTS;
    private static final int INVENTORY_END = OUTPUT + 27 + COLUMNS;
    /** How far past their own reach a player may stand. Sable's check, so it works on a vessel too, whose blocks sit far off in a plot. */
    private static final double REACH = 4.0;

    private final BlockPos pos;
    /** On the server, the extractor it was opened on: a new one put in the same place is not this one, and its slots are not these. */
    @Nullable
    private final MatterExtractorBlockEntity extractor;

    /** On the client: the slots arrive from the server; the lines are read from the block entity at {@link #pos()}. */
    public MatterExtractorMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, new ItemStackHandler(OUTPUT), buffer.readBlockPos(), null);
    }

    public MatterExtractorMenu(int id, Inventory inventory, MatterExtractorBlockEntity extractor) {
        this(id, inventory, extractor.inventory(), extractor.getBlockPos(), extractor);
    }

    private MatterExtractorMenu(int id, Inventory inventory, IItemHandler output, BlockPos pos, @Nullable MatterExtractorBlockEntity extractor) {
        super(ModMenus.MATTER_EXTRACTOR.get(), id);
        this.pos = pos;
        this.extractor = extractor;
        for (int slot = 0; slot < OUTPUT; slot++) {
            addSlot(new OutputSlot(output, slot, GRID_X + slot % 3 * STEP, GRID_Y + slot / 3 * STEP));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < COLUMNS; col++) {
                addSlot(new Slot(inventory, COLUMNS + row * COLUMNS + col, SLOT_X + col * STEP, INVENTORY_Y + row * STEP));
            }
        }
        for (int col = 0; col < COLUMNS; col++) {
            addSlot(new Slot(inventory, col, SLOT_X + col * STEP, HOTBAR_Y));
        }
    }

    /**
     * An output slot: taken from, never put in. A shift-click changes its stack in place and then calls {@code setChanged}, which on a plain
     * {@link SlotItemHandler} goes nowhere, so this writes the stack back through the handler, which marks the block entity (as the
     * Monolith's tributes do).
     */
    private static final class OutputSlot extends SlotItemHandler {
        OutputSlot(IItemHandler handler, int index, int x, int y) {
            super(handler, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public void setChanged() {
            if (getItemHandler() instanceof IItemHandlerModifiable handler) {
                handler.setStackInSlot(getSlotIndex(), getItem());
            }
            super.setChanged();
        }
    }

    /** Where the extractor is, for the screen to find its block entity. */
    public BlockPos pos() {
        return pos;
    }

    /** A click with shift takes an output stack into the inventory; from the inventory it goes nowhere, as nothing goes in. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= OUTPUT) {
            return ItemStack.EMPTY;
        }
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (!moveItemStackTo(stack, OUTPUT, INVENTORY_END, true)) {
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
        boolean there = extractor == null ? player.level().getBlockEntity(pos) instanceof MatterExtractorBlockEntity
                : player.level().getBlockEntity(pos) == extractor && !extractor.isRemoved();
        return there && player.canInteractWithBlock(pos, REACH);
    }
}
