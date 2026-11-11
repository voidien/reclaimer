package com.voidreclaimer.station;

import com.voidreclaimer.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/**
 * A Gravity Generator's screen (the owner's answer of 2026-11-10: one screen on a right-click): no slots, only buttons. The client reads
 * the settings from its own copy of the block entity, which the server sends on every change; a button press comes back as a menu
 * button ({@link #clickMenuButton}), so the server checks the player still stands by the block.
 */
public class GravityGeneratorMenu extends AbstractContainerMenu {
    /** Swaps the shape, sphere or box. */
    public static final int SHAPE = 0;
    /** Swaps the mode, point or plane. */
    public static final int MODE = 1;
    /** The settings a stepper changes, in {@link #button}'s order. */
    public static final int RADIUS = 0;
    public static final int WIDTH = 1;
    public static final int HEIGHT = 2;
    public static final int DEPTH = 3;
    public static final int STRENGTH = 4;
    /** A shift-click's step: blocks for a size, tenths for the strength. A plain click steps by one. */
    public static final int BIG_SIZE = 8;
    public static final int BIG_STRENGTH = 5;
    private static final int FIRST_STEP = 2;
    private static final int STEPS = 4;
    /** How far past their own reach a player may stand. Sable's check, so it works on a ship too. */
    private static final double REACH = 4.0;

    private final BlockPos pos;
    /** On the server, the generator it was opened on. */
    @javax.annotation.Nullable
    private final GravityGeneratorBlockEntity generator;

    /** On the client. */
    public GravityGeneratorMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, buffer.readBlockPos(), null);
    }

    /** On the server, for {@code generator}. */
    public GravityGeneratorMenu(int id, GravityGeneratorBlockEntity generator) {
        this(id, generator.getBlockPos(), generator);
    }

    private GravityGeneratorMenu(int id, BlockPos pos, @javax.annotation.Nullable GravityGeneratorBlockEntity generator) {
        super(ModMenus.GRAVITY_GENERATOR.get(), id);
        this.pos = pos;
        this.generator = generator;
    }

    public BlockPos pos() {
        return pos;
    }

    /** The button that steps {@code setting} up or down, by one or by a shift-click's big step. */
    public static int button(int setting, boolean up, boolean big) {
        return FIRST_STEP + setting * STEPS + (up ? 1 : 0) + (big ? 2 : 0);
    }

    /** The setting a stepper button changes, or -1 for a button that is no stepper. */
    public static int setting(int button) {
        int setting = Math.floorDiv(button - FIRST_STEP, STEPS);
        return button >= FIRST_STEP && setting <= STRENGTH ? setting : -1;
    }

    /** How far a stepper button moves its setting: blocks for a size, tenths for the strength. */
    public static int step(int button) {
        int bits = Math.floorMod(button - FIRST_STEP, STEPS);
        int size = (bits & 2) == 0 ? 1 : setting(button) == STRENGTH ? BIG_STRENGTH : BIG_SIZE;
        return (bits & 1) != 0 ? size : -size;
    }

    /** A strength a step of {@code tenths} on from {@code strength}, on the tenths, so ten steps down from 1 is 0 exactly. */
    public static double strengthAfter(double strength, int tenths) {
        return (Math.round(strength * 10.0) + tenths) / 10.0;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (generator == null || generator.isRemoved()) {
            return false;
        }
        if (id == SHAPE) {
            generator.setBoxShape(!generator.boxShape());
            return true;
        }
        if (id == MODE) {
            generator.setMode(generator.mode().other());
            return true;
        }
        int step = step(id);
        switch (setting(id)) {
            case RADIUS -> generator.setRadius(generator.radius() + step);
            case WIDTH -> generator.setBox(generator.width() + step, generator.height(), generator.depth());
            case HEIGHT -> generator.setBox(generator.width(), generator.height() + step, generator.depth());
            case DEPTH -> generator.setBox(generator.width(), generator.height(), generator.depth() + step);
            case STRENGTH -> generator.setStrength(strengthAfter(generator.strength(), step));
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        boolean there = generator == null ? player.level().getBlockEntity(pos) instanceof GravityGeneratorBlockEntity
                : player.level().getBlockEntity(pos) == generator && !generator.isRemoved();
        return there && player.canInteractWithBlock(pos, REACH);
    }
}
